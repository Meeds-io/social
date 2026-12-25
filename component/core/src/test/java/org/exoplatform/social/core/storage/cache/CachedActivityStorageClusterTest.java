/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.social.core.storage.cache;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Before;
import org.junit.Test;

import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.cache.concurrent.ConcurrentFIFOExoCache;
import org.exoplatform.services.cache.invalidation.AsyncInvalidationExoCache;
import org.exoplatform.services.cache.invalidation.HashCode;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.storage.RDBMSActivityStorageImpl;
import org.exoplatform.social.core.jpa.storage.RDBMSRelationshipStorageImpl;
import org.exoplatform.social.core.relationship.model.Relationship;
import org.exoplatform.social.core.storage.api.IdentityStorage;

/**
 * Two nodes of a cluster, each with its own activity storages over its own
 * {@link AsyncInvalidationExoCache} of the activity, activity list and activity
 * count caches, each wrapping the replicated cache of its node. A put on a
 * replicated cache is a message to the other node, which receives the key and
 * the hash after their externalization, without the value. The list and count
 * caches hold nothing, so no change sends a message about them.
 */
@SuppressWarnings({ "rawtypes", "unchecked" })
public class CachedActivityStorageClusterTest {

  private static final String                  METADATA_OBJECT_TYPE = "news";

  private static final String                  METADATA_OBJECT_ID   = "5";

  private final Map<String, String>            titles               = new ConcurrentHashMap<>();

  private Node                                 node1;

  private Node                                 node2;

  @Before
  public void setUp() {
    node1 = new Node();
    node2 = new Node();
    node1.activityCacheReplica.other = node2.activityCacheReplica;
    node2.activityCacheReplica.other = node1.activityCacheReplica;
    node1.listsReplica.other = node2.listsReplica;
    node2.listsReplica.other = node1.listsReplica;
    node1.countsReplica.other = node2.countsReplica;
    node2.countsReplica.other = node1.countsReplica;
  }

  @Test
  public void testAnUpdateOfAnActivityHeldByBothNodesSendsNoListMessage() {
    loadOnBothNodes("1");

    titles.put("1", "liked");
    node1.activityStorage.updateActivity(activity("1"));

    assertEvictedOnBothNodes("1", "liked");
    assertNoListMessage();
  }

  @Test
  public void testASelectionOfActivitiesSendsNoListMessage() {
    loadOnBothNodes("1", "2", "3");

    titles.replaceAll((id, title) -> "selected");
    assertTrue(node1.activityStorage.clearActivityByMetadataObject(METADATA_OBJECT_TYPE, METADATA_OBJECT_ID));

    for (String id : List.of("1", "2", "3")) {
      assertEvictedOnBothNodes(id, "selected");
    }
    assertNoListMessage();
  }

  @Test
  public void testANewCommentSendsNoListMessage() {
    loadOnBothNodes("1");
    titles.put("comment2", "a comment");
    ExoSocialActivity comment = activity("comment2");

    titles.put("1", "commented");
    node1.activityStorage.saveComment(activity("1"), comment);

    assertEvictedOnBothNodes("1", "commented");
    assertNoListMessage();
  }

  @Test
  public void testTheWritesOfAnActivitySendNoListMessage() {
    loadOnBothNodes("1");

    titles.put("1", "saved");
    node1.activityStorage.saveActivity(johnIdentity(), activity("1"));
    assertEvictedOnBothNodes("1", "saved");

    titles.put("1", "published");
    node1.activityStorage.publishScheduledActivity("1");
    assertEvictedOnBothNodes("1", "published");

    titles.put("1", "hidden");
    node1.activityStorage.hideActivity("1");
    assertEvictedOnBothNodes("1", "hidden");

    titles.put("1", "cleared");
    node1.activityStorage.clearActivityCached("1");
    assertEvictedOnBothNodes("1", "cleared");

    titles.put("1", "owner cleared");
    node1.activityStorage.clearOwnerCache("john");
    assertEvictedOnBothNodes("1", "owner cleared");

    titles.put("1", "stream cleared");
    node1.activityStorage.clearOwnerStreamCache("sales");
    assertEvictedOnBothNodes("1", "stream cleared");

    assertNoListMessage();
  }

  @Test
  public void testAConfirmedRelationshipSendsNoListMessage() {
    Identity receiver = new Identity(OrganizationIdentityProvider.NAME, "mary");
    receiver.setId("2");
    Relationship relationship = new Relationship(johnIdentity(), receiver, Relationship.Type.CONFIRMED);
    relationship.setId("10");

    node1.relationshipStorage.saveRelationship(relationship);

    assertNoListMessage();
  }

  @Test
  public void testAClearOfTheListCachesIsStillSentToTheCluster() {
    node1.activityStorage.clearCache();

    assertEquals(1, node1.listsReplica.sent.get());
    assertEquals(1, node1.countsReplica.sent.get());
  }

  private void loadOnBothNodes(String... ids) {
    for (String id : ids) {
      titles.put(id, "former");
      assertEquals("former", node1.activityStorage.getActivity(id).getTitle());
      assertEquals("former", node2.activityStorage.getActivity(id).getTitle());
    }
  }

  private void assertEvictedOnBothNodes(String id, String title) {
    assertEquals(title, node1.activityStorage.getActivity(id).getTitle());
    assertEquals(title, node2.activityStorage.getActivity(id).getTitle());
  }

  private void assertNoListMessage() {
    assertEquals("Messages of the writing node about the activity lists", 0, node1.listsReplica.sent.get());
    assertEquals("Messages of the writing node about the activity counts", 0, node1.countsReplica.sent.get());
    assertEquals("Messages of the other node about the activity lists", 0, node2.listsReplica.sent.get());
    assertEquals("Messages of the other node about the activity counts", 0, node2.countsReplica.sent.get());
  }

  private ExoSocialActivity activity(String id) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(id);
    activity.setTitle(titles.get(id));
    activity.setUserId("john");
    activity.setStreamOwner("sales");
    activity.setUpdated(new Date().getTime());
    activity.setMetadataObjectType(METADATA_OBJECT_TYPE);
    activity.setMetadataObjectId(METADATA_OBJECT_ID);
    return activity;
  }

  private Identity johnIdentity() {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, "john");
    identity.setId("1");
    return identity;
  }

  private class Node {

    private final ReplicatedCache           activityCacheReplica = new ReplicatedCache("social.ActivityCache");

    private final ReplicatedCache           listsReplica         = new ReplicatedCache("social.ActivitiesCache");

    private final ReplicatedCache           countsReplica        = new ReplicatedCache("social.ActivitiesCountCache");

    private final CachedActivityStorage     activityStorage;

    private final CachedRelationshipStorage relationshipStorage;

    private Node() {
      ExoCache activityCache = new AsyncInvalidationExoCache(activityCacheReplica);
      ExoCache listsCache = new AsyncInvalidationExoCache(listsReplica);
      ExoCache countsCache = new AsyncInvalidationExoCache(countsReplica);
      SocialStorageCacheService cacheService = mock(SocialStorageCacheService.class);
      when(cacheService.getActivityCache()).thenReturn(activityCache);
      when(cacheService.getActivitiesCache()).thenReturn(listsCache);
      when(cacheService.getActivitiesCountCache()).thenReturn(countsCache);
      when(cacheService.getRelationshipCache()).thenReturn(mock(ExoCache.class));
      when(cacheService.getRelationshipCacheByIdentity()).thenReturn(mock(ExoCache.class));
      when(cacheService.getRelationshipsCount()).thenReturn(mock(ExoCache.class));
      when(cacheService.getRelationshipsCache()).thenReturn(mock(ExoCache.class));
      when(cacheService.getSuggestionCache()).thenReturn(mock(ExoCache.class));
      when(cacheService.getIdentityCache()).thenReturn(mock(ExoCache.class));

      RDBMSActivityStorageImpl storage = mock(RDBMSActivityStorageImpl.class);
      when(storage.getActivity(anyString())).thenAnswer(invocation -> activity(invocation.getArgument(0)));
      when(storage.saveActivity(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
      when(storage.publishScheduledActivity(anyString())).thenAnswer(invocation -> activity(invocation.getArgument(0)));
      when(storage.hideActivity(anyString())).thenAnswer(invocation -> activity(invocation.getArgument(0)));
      doAnswer(invocation -> null).when(storage).updateActivity(any());
      this.activityStorage = new CachedActivityStorage(storage, cacheService);

      RDBMSRelationshipStorageImpl rdbmsRelationshipStorage = mock(RDBMSRelationshipStorageImpl.class);
      when(rdbmsRelationshipStorage.saveRelationship(any())).thenAnswer(invocation -> invocation.getArgument(0));
      this.relationshipStorage = new CachedRelationshipStorage(rdbmsRelationshipStorage,
                                                               mock(IdentityStorage.class),
                                                               cacheService);
    }
  }

  /**
   * The replicated cache of one node: it counts the puts of its node, and sends
   * each of them to the other node's replicated cache.
   */
  private static class ReplicatedCache extends ConcurrentFIFOExoCache<Serializable, HashCode<Object>> {

    private final AtomicInteger sent = new AtomicInteger();

    private ReplicatedCache     other;

    ReplicatedCache(String name) {
      super(name, 1000);
    }

    @Override
    public void put(Serializable key, HashCode<Object> value) {
      sent.incrementAndGet();
      super.put(key, value);
      other.receive(externalize(key), externalize(value));
    }

    private void receive(Serializable key, HashCode<Object> value) {
      super.put(key, value);
    }

    private static <T> T externalize(T object) {
      try {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
          output.writeObject(object);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
          return (T) input.readObject();
        }
      } catch (IOException | ClassNotFoundException e) {
        throw new IllegalStateException(e);
      }
    }
  }

}
