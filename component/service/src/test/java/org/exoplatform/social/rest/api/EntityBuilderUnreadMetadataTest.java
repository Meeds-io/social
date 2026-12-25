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
package org.exoplatform.social.rest.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.rest.entity.MetadataItemEntity;

/**
 * The unread markers are not held by the cached activity: they are read for the
 * authenticated user at rendering, in one query for a page
 */
public class EntityBuilderUnreadMetadataTest {

  private static final long JOHN = 11L;

  private static final long MARY = 12L;

  private MetadataService   metadataService;

  private IdentityManager   identityManager;

  @Before
  public void setUp() throws Exception {
    metadataService = mock(MetadataService.class);
    identityManager = mock(IdentityManager.class);
    Identity spaceIdentity = mock(Identity.class);
    lenient().when(spaceIdentity.getId()).thenReturn("5");
    lenient().when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(spaceIdentity);
    setStaticField("metadataService", metadataService);
    setStaticField("identityManager", identityManager);
  }

  @After
  public void tearDown() throws Exception {
    setStaticField("metadataService", null);
    setStaticField("identityManager", null);
  }

  @Test
  public void testOneQueryForThePageAndNonePerActivity() {
    List<ExoSocialActivity> activities = List.of(spaceActivity("1"), spaceActivity("2"), spaceActivity("3"));
    MetadataItem marker = unreadItem(JOHN, new MetadataObject("activity", "2"));
    when(metadataService.getMetadataItemsByMetadataAndObjects(any(), any())).thenReturn(List.of(marker));

    Map<MetadataObject, List<MetadataItem>> unreadItems = EntityBuilder.loadUnreadItems(activities, identity(JOHN), null);
    assertNull(publish(activities.get(0), JOHN, unreadItems));
    assertEquals(1, publish(activities.get(1), JOHN, unreadItems).get("unread").size());
    assertNull(publish(activities.get(2), JOHN, unreadItems));

    ArgumentCaptor<MetadataKey> key = ArgumentCaptor.forClass(MetadataKey.class);
    verify(metadataService, times(1)).getMetadataItemsByMetadataAndObjects(key.capture(), any());
    assertEquals(new MetadataKey("unread", String.valueOf(JOHN), JOHN), key.getValue());
  }

  @Test
  public void testTwoReadersOfTheSameCachedActivity() {
    ExoSocialActivity activity = spaceActivity("1");
    MetadataItem favorite = item("favorites", JOHN, 0L, new MetadataObject("activity", "1"));
    Map<String, List<MetadataItem>> cachedMetadatas = Collections.unmodifiableMap(Map.of("favorites", List.of(favorite)));
    activity.setMetadatas(cachedMetadatas);
    MetadataItem marker = unreadItem(JOHN, new MetadataObject("activity", "1"));
    when(metadataService.getMetadataItemsByMetadataAndObjects(new MetadataKey("unread", String.valueOf(JOHN), JOHN),
                                                              List.of(activity.getMetadataObject())))
                                                                                                    .thenReturn(List.of(marker));

    Map<String, List<MetadataItemEntity>> johnMetadatas = EntityBuilder.retrieveMetadataItems(activity, identity(JOHN));
    Map<String, List<MetadataItemEntity>> maryMetadatas = EntityBuilder.retrieveMetadataItems(activity, identity(MARY));

    MetadataItemEntity published = johnMetadatas.get("unread").get(0);
    assertEquals(marker.getId(), published.getId());
    assertEquals(marker.getMetadata().getName(), published.getName());
    assertEquals("1", published.getObjectId());
    assertEquals(marker.getProperties(), published.getProperties());
    assertEquals(1, johnMetadatas.get("favorites").size());
    assertEquals(Collections.singleton("favorites"), maryMetadatas.keySet());
    assertEquals(Collections.singleton("favorites"), activity.getMetadatas().keySet());
  }

  @Test
  public void testContentBackedActivityReadsTheMarkerOfItsContent() {
    ExoSocialActivity activity = spaceActivity("1");
    activity.setMetadataObjectType("news");
    activity.setMetadataObjectId("9");
    MetadataItem marker = unreadItem(JOHN, new MetadataObject("news", "9"));
    when(metadataService.getMetadataItemsByMetadataAndObjects(any(),
                                                              any())).thenReturn(List.of(marker));

    assertEquals("9", EntityBuilder.retrieveMetadataItems(activity, identity(JOHN)).get("unread").get(0).getObjectId());
    verify(metadataService).getMetadataItemsByMetadataAndObjects(new MetadataKey("unread", String.valueOf(JOHN), JOHN),
                                                                 List.of(new MetadataObject("news", "9")));
  }

  @Test
  public void testNoQueryOutsideSpaces() {
    ExoSocialActivity activity = spaceActivity("1");
    activity.setSpaceId(null);

    assertNull(EntityBuilder.retrieveMetadataItems(activity, identity(JOHN)));
    verifyNoInteractions(metadataService);
  }

  private Map<String, List<MetadataItemEntity>> publish(ExoSocialActivity activity,
                                                        long userId,
                                                        Map<MetadataObject, List<MetadataItem>> unreadItems) {
    return EntityBuilder.retrieveMetadataItems(activity, identity(userId), unreadItems);
  }

  private ExoSocialActivity spaceActivity(String id) {
    ExoSocialActivityImpl activity = new ExoSocialActivityImpl();
    activity.setId(id);
    activity.setStreamOwner("testspace");
    activity.setSpaceId("3");
    return activity;
  }

  private Identity identity(long id) {
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn(String.valueOf(id));
    return identity;
  }

  private MetadataItem unreadItem(long userId, MetadataObject object) {
    return item("unread", userId, userId, object);
  }

  private MetadataItem item(String type, long creatorId, long audienceId, MetadataObject object) {
    Metadata metadata = new Metadata();
    metadata.setName(String.valueOf(creatorId));
    metadata.setAudienceId(audienceId);
    metadata.setType(new MetadataType(6L, type));
    return new MetadataItem(100L + creatorId,
                            metadata,
                            object,
                            creatorId,
                            System.currentTimeMillis(),
                            Map.of("activityId", object.getId()));
  }

  private void setStaticField(String name, Object value) throws Exception {
    Field field = EntityBuilder.class.getDeclaredField(name);
    field.setAccessible(true); // NOSONAR
    field.set(null, value);
  }

}
