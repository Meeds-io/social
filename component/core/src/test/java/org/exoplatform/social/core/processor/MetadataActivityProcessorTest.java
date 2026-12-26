/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package org.exoplatform.social.core.processor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.collections.MapUtils;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ObjectParameter;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.dao.jpa.MetadataDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.MetadataItemDAO;
import org.exoplatform.social.core.jpa.storage.entity.MetadataItemEntity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.metadata.storage.MetadataStorage;
import org.exoplatform.social.core.test.AbstractCoreTest;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.MetadataTypePlugin;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;

public class MetadataActivityProcessorTest extends AbstractCoreTest {

  private static final Log        LOG                = ExoLogger.getLogger(MetadataActivityProcessorTest.class);

  private static final String     METADATA_TYPE_NAME = "testMetadataActivityProcessor";

  private static final String     UNREAD_TYPE_NAME   = "unread";

  private Identity                rootIdentity;

  private Identity                johnIdentity;

  private Identity                maryIdentity;

  private ActivityManager         activityManager;

  private IdentityManager         identityManager;

  private MetadataService         metadataService;

  private MetadataDAO             metadataDAO;

  private MetadataItemDAO         metadataItemDAO;

  private List<ExoSocialActivity> tearDownActivityList;

  @Override
  public void setUp() throws Exception {
    try {
      super.setUp();
    } catch (Exception e) {
      LOG.error("Error initializing parent Test class", e);
    }
    identityManager = getContainer().getComponentInstanceOfType(IdentityManager.class);
    activityManager = getContainer().getComponentInstanceOfType(ActivityManager.class);
    metadataService = getContainer().getComponentInstanceOfType(MetadataService.class);
    metadataDAO = getContainer().getComponentInstanceOfType(MetadataDAO.class);
    metadataItemDAO = getContainer().getComponentInstanceOfType(MetadataItemDAO.class);
    // The clean-up of a test deletes the metadatas by the DAO, that the cache ignores
    getContainer().getComponentInstanceOfType(MetadataStorage.class).clearCaches();
    if (metadataService.getMetadataTypeByName(METADATA_TYPE_NAME) == null) {
      MetadataTypePlugin userMetadataTypePlugin = new MetadataTypePlugin(newParam(58466, METADATA_TYPE_NAME)) {
        @Override
        public boolean isAllowMultipleItemsPerObject() {
          return true;
        }

        @Override
        public boolean isShareable() {
          return true;
        }
      };
      metadataService.addMetadataTypePlugin(userMetadataTypePlugin);
    }

    rootIdentity = identityManager.getOrCreateUserIdentity("root");
    johnIdentity = identityManager.getOrCreateUserIdentity("john");
    maryIdentity = identityManager.getOrCreateUserIdentity("mary");
    tearDownActivityList = new ArrayList<>();
  }

  @Override
  public void tearDown() throws Exception {
    restartTransaction();
    identityManager.deleteIdentity(rootIdentity);
    identityManager.deleteIdentity(johnIdentity);
    identityManager.deleteIdentity(maryIdentity);
    metadataDAO.deleteAll();

    for (ExoSocialActivity activity : tearDownActivityList) {
      try {
        activityManager.deleteActivity(activity.getId());
      } catch (Exception e) {
        LOG.warn("can not delete activity with id: " + activity.getId());
      }
    }

    super.tearDown();
  }

  public void testSaveActivity() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    tearDownActivityList.add(activity);

    long creatorId = Long.parseLong(johnIdentity.getId());
    long audienceId = creatorId;
    String metadataName = "testMetadata2";
    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME,
                                              metadataName,
                                              audienceId);
    MetadataObject metadataObject = new MetadataObject(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE,
                                                       activity.getId(),
                                                       null);
    MetadataItem metadataItem = metadataService.createMetadataItem(metadataObject, metadataKey, creatorId);
    assertNotNull(metadataItem);
    assertTrue(metadataItem.getId() > 0);

    List<MetadataItem> metadataItems = metadataService.getMetadataItemsByObject(metadataObject);
    assertNotNull(metadataItem);
    assertEquals(1, metadataItems.size());

    activity = activityManager.getActivity(activity.getId());
    assertNotNull(activity.getMetadatas());
    assertEquals(1, activity.getMetadatas().size());
    assertNotNull(activity.getMetadatas().get(METADATA_TYPE_NAME));
    assertEquals(metadataItems, activity.getMetadatas().get(METADATA_TYPE_NAME));
  }

  public void testSaveActivityWithSpecificMetadataObject() throws Exception {
    String activityTitle = "activity title";
    String userId = johnIdentity.getId();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle(activityTitle);
    activity.setUserId(userId);
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    tearDownActivityList.add(activity);

    long creatorId = Long.parseLong(johnIdentity.getId());
    long audienceId = creatorId;
    String metadataName = "testMetadata2";
    MetadataKey metadataKey = new MetadataKey(METADATA_TYPE_NAME,
                                              metadataName,
                                              audienceId);

    String specificMetadataObjectType = "CUSTOME_METADATA_OBJECT_TYPE";
    String specificMetadataObjectId = "CUSTOME_METADATA_OBJECT_ID";

    MetadataObject metadataObject = new MetadataObject(specificMetadataObjectType,
                                                       specificMetadataObjectId,
                                                       null);
    MetadataItem metadataItem = metadataService.createMetadataItem(metadataObject, metadataKey, creatorId);
    assertNotNull(metadataItem);
    assertTrue(metadataItem.getId() > 0);

    List<MetadataItem> metadataItems = metadataService.getMetadataItemsByObject(metadataObject);
    assertNotNull(metadataItem);
    assertEquals(1, metadataItems.size());

    activity = activityManager.getActivity(activity.getId());
    assertTrue(MapUtils.isEmpty(activity.getMetadatas()));

    activity.setMetadataObjectType(specificMetadataObjectType);
    activity.setMetadataObjectId(specificMetadataObjectId);
    activityManager.saveActivityNoReturn(activity);

    activity = activityManager.getActivity(activity.getId());
    assertNotNull(activity.getMetadatas());
    assertEquals(1, activity.getMetadatas().size());
    assertNotNull(activity.getMetadatas().get(METADATA_TYPE_NAME));
    assertEquals(metadataItems, activity.getMetadatas().get(METADATA_TYPE_NAME));
  }

  /**
   * The unread markers of N members neither reload the cached post nor enter it
   */
  public void testUnreadItemsNeitherReloadNorEnterTheCachedActivity() throws Exception {
    registerUnreadType();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("unread markers");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    tearDownActivityList.add(activity);

    long cacheTime = activityManager.getActivity(activity.getId()).getCacheTime();
    MetadataObject metadataObject = new MetadataObject(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE,
                                                       activity.getId());
    for (Identity member : List.of(rootIdentity, johnIdentity, maryIdentity)) {
      // A reload after an eviction would carry a later time
      Thread.sleep(5);
      markUnread(member, metadataObject);
      ExoSocialActivity cachedActivity = activityManager.getActivity(activity.getId());
      assertEquals(cacheTime, cachedActivity.getCacheTime());
      assertTrue(MapUtils.isEmpty(cachedActivity.getMetadatas()));
    }
    assertEquals(3, metadataService.getMetadataItemsByObject(metadataObject).size());

    // An item of another type makes the post reload: the markers stay out of it
    long johnId = Long.parseLong(johnIdentity.getId());
    metadataService.createMetadataItem(metadataObject, new MetadataKey(METADATA_TYPE_NAME, "reload", johnId), johnId);
    assertEquals(Set.of(METADATA_TYPE_NAME), activityManager.getActivity(activity.getId()).getMetadatas().keySet());
    assertEquals(1, metadataService.getMetadataItemsByObjectExcludingType(metadataObject, UNREAD_TYPE_NAME).size());
  }

  /**
   * One reader's markers on several objects, by the real query
   */
  public void testGetMetadataItemsByMetadataAndObjects() throws Exception {
    registerUnreadType();
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("unread markers of a reader");
    activity.setUserId(johnIdentity.getId());
    activityManager.saveActivityNoReturn(johnIdentity, activity);
    tearDownActivityList.add(activity);
    MetadataObject activityObject = new MetadataObject(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE,
                                                       activity.getId());
    MetadataObject newsObject = new MetadataObject("news", "1002");
    // Matches a requested type and a requested id, but not a requested pair
    MetadataObject otherPair = new MetadataObject("news", activity.getId());
    MetadataItem activityItem = markUnread(johnIdentity, activityObject);
    MetadataItem newsItem = markUnread(johnIdentity, newsObject);
    MetadataItem otherPairItem = markUnread(johnIdentity, otherPair);
    markUnread(maryIdentity, activityObject);
    restartTransaction();

    long johnId = Long.parseLong(johnIdentity.getId());
    MetadataKey johnKey = new MetadataKey(UNREAD_TYPE_NAME, johnIdentity.getId(), johnId);
    List<MetadataItem> items = metadataService.getMetadataItemsByMetadataAndObjects(johnKey,
                                                                                    List.of(activityObject, newsObject));
    assertEquals(2, items.size());
    assertEquals(List.of(newsItem.getId(), activityItem.getId()), items.stream().map(MetadataItem::getId).toList());
    assertEquals("5", items.get(1).getProperties().get("activityId"));
    assertTrue(metadataService.getMetadataItemsByMetadataAndObjects(johnKey, new ArrayList<>()).isEmpty());

    // Two objects of the same id aren't one object
    items = metadataService.getMetadataItemsByMetadataAndObjects(johnKey, List.of(activityObject, otherPair));
    assertEquals(List.of(otherPairItem.getId(), activityItem.getId()), items.stream().map(MetadataItem::getId).toList());

    // The read of one object gives the same items as the read of several
    items = metadataService.getMetadataItemsByMetadataAndObjects(johnKey, List.of(activityObject));
    assertEquals(List.of(activityItem.getId()), items.stream().map(MetadataItem::getId).toList());
    assertEquals("5", items.get(0).getProperties().get("activityId"));

    long rootId = Long.parseLong(rootIdentity.getId());
    MetadataKey rootKey = new MetadataKey(UNREAD_TYPE_NAME, rootIdentity.getId(), rootId);
    assertTrue(metadataService.getMetadataItemsByMetadataAndObjects(rootKey, List.of(activityObject)).isEmpty());
  }

  /**
   * The query of one object reads the rows of this object only, the newest
   * first: read on the DAO, since the storage drops the rows of the other
   * objects
   */
  public void testQueryOfOneObjectReadsItsRowsOnly() throws Exception {
    registerUnreadType();
    MetadataObject readObject = new MetadataObject(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE, "1003");
    MetadataItem olderItem = markUnread(johnIdentity, readObject);
    MetadataItem newerItem = markUnread(johnIdentity, readObject);
    markUnread(johnIdentity, new MetadataObject(readObject.getType(), "1004"));
    markUnread(johnIdentity, new MetadataObject("news", readObject.getId()));
    markUnread(maryIdentity, readObject);
    restartTransaction();

    List<Long> itemIds = metadataItemDAO.getMetadataItemsByMetadataAndObjects(olderItem.getMetadata().getId(),
                                                                              List.of(readObject.getType()),
                                                                              List.of(readObject.getId()))
                                        .stream()
                                        .map(MetadataItemEntity::getId)
                                        .toList();
    assertEquals(List.of(newerItem.getId(), olderItem.getId()), itemIds);
  }

  /**
   * The items come with their metadata and the properties of both: one
   * statement, for one object as for several
   */
  public void testMarkersAreReadInOneStatement() throws Exception {
    registerUnreadType();
    MetadataObject readObject = new MetadataObject(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE, "1005");
    MetadataItem item = markUnread(johnIdentity, readObject);
    markUnread(johnIdentity, new MetadataObject(readObject.getType(), "1006"));

    assertReadInOneStatement(item, List.of("1005"), 1);
    assertReadInOneStatement(item, List.of("1005", "1006"), 2);
  }

  /**
   * The own items of a comment are read by the query that excludes nothing, the
   * ones of an object it is bound to as the ones of a post
   */
  public void testCommentItemsAreReadWithoutExclusion() {
    MetadataService mockedService = mock(MetadataService.class);
    MetadataActivityProcessor processor = new MetadataActivityProcessor(mockedService, new InitParams());
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setId("comment12");
    comment.isComment(true);
    MetadataItem item = mock(MetadataItem.class, RETURNS_DEEP_STUBS);
    when(item.getMetadata().getType().getName()).thenReturn(METADATA_TYPE_NAME);
    when(mockedService.getMetadataItemsByObject(comment.getMetadataObject())).thenReturn(List.of(item));
    processor.processActivity(comment);
    assertEquals(Map.of(METADATA_TYPE_NAME, List.of(item)), comment.getMetadatas());
    verify(mockedService, never()).getMetadataItemsByObjectExcludingType(any(), any());

    ExoSocialActivity commentOfNews = new ExoSocialActivityImpl();
    commentOfNews.setId("comment13");
    commentOfNews.isComment(true);
    commentOfNews.setMetadataObjectType("news");
    commentOfNews.setMetadataObjectId("1002");
    processor.processActivity(commentOfNews);
    verify(mockedService).getMetadataItemsByObjectExcludingType(commentOfNews.getMetadataObject(), UNREAD_TYPE_NAME);

    ExoSocialActivity post = new ExoSocialActivityImpl();
    post.setId("12");
    processor.processActivity(post);
    verify(mockedService).getMetadataItemsByObjectExcludingType(post.getMetadataObject(), UNREAD_TYPE_NAME);
    verify(mockedService, times(1)).getMetadataItemsByObject(any());
  }

  private void assertReadInOneStatement(MetadataItem item, List<String> objectIds, int expectedItems) {
    // No entity of a former read is kept
    restartTransaction();
    Statistics statistics = getContainer().getComponentInstanceOfType(EntityManagerService.class)
                                          .getEntityManager()
                                          .getEntityManagerFactory()
                                          .unwrap(SessionFactory.class)
                                          .getStatistics();
    boolean enabled = statistics.isStatisticsEnabled();
    statistics.setStatisticsEnabled(true);
    try {
      long before = statistics.getPrepareStatementCount();
      List<MetadataItemEntity> items = metadataItemDAO.getMetadataItemsByMetadataAndObjects(item.getMetadata().getId(),
                                                                                            List.of(item.getObjectType()),
                                                                                            objectIds);
      assertEquals(expectedItems, items.size());
      assertEquals("5", items.get(0).getProperties().get("activityId"));
      assertEquals(1, statistics.getPrepareStatementCount() - before);
    } finally {
      statistics.setStatisticsEnabled(enabled);
    }
  }

  private void registerUnreadType() {
    if (metadataService.getMetadataTypeByName(UNREAD_TYPE_NAME) == null) {
      metadataService.addMetadataTypePlugin(new MetadataTypePlugin(newParam(58467, UNREAD_TYPE_NAME)) {
        @Override
        public boolean isAllowMultipleItemsPerObject() {
          return true;
        }
      });
    }
  }

  private MetadataItem markUnread(Identity member, MetadataObject metadataObject) throws Exception {
    long memberId = Long.parseLong(member.getId());
    return metadataService.createMetadataItem(metadataObject,
                                              new MetadataKey(UNREAD_TYPE_NAME, member.getId(), memberId),
                                              Map.of("activityId", "5"),
                                              memberId);
  }

  private InitParams newParam(long id, String name) {
    InitParams params = new InitParams();
    MetadataType metadataType = new MetadataType(id, name);
    ObjectParameter parameter = new ObjectParameter();
    parameter.setName("metadataType");
    parameter.setObject(metadataType);
    params.addParameter(parameter);
    return params;
  }

}
