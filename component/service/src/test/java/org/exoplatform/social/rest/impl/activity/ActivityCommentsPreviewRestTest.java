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
package org.exoplatform.social.rest.impl.activity;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.social.core.BaseActivityProcessorPlugin;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.RDBMSActivityStorageImpl;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.service.test.AbstractResourceTest;

public class ActivityCommentsPreviewRestTest extends AbstractResourceTest {

  private static final String PREVIEW_EXPAND = "identity,likes,shared,commentsPreview,subComments,favorite,"
      + "totalCommentsCount,viewersCount";

  private ActivityManager     activityManager;

  private ActivityRest        activityRest;

  private Identity            rootIdentity;

  private Identity            johnIdentity;

  private Identity            maryIdentity;

  private Identity            demoIdentity;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    System.setProperty("gatein.email.domain.url", "localhost:8080");

    IdentityStorage identityStorage = getContainer().getComponentInstanceOfType(IdentityStorage.class);
    activityManager = getContainer().getComponentInstanceOfType(ActivityManager.class);
    // EntityBuilder keeps the first ActivityManager it uses, which another test
    // class may have given it
    ReflectionTestUtils.setField(EntityBuilder.class, "activityManager", activityManager);
    rootIdentity = new Identity("organization", "root");
    johnIdentity = new Identity("organization", "john");
    maryIdentity = new Identity("organization", "mary");
    demoIdentity = new Identity("organization", "demo");
    identityStorage.saveIdentity(rootIdentity);
    identityStorage.saveIdentity(johnIdentity);
    identityStorage.saveIdentity(maryIdentity);
    identityStorage.saveIdentity(demoIdentity);

    activityRest = new ActivityRest(activityManager,
                                    identityManager,
                                    getContainer().getComponentInstanceOfType(SpaceService.class),
                                    null);
    registry(activityRest);
    restartTransaction();
    startSessionAs("root");
  }

  @Override
  public void tearDown() throws Exception {
    removeResource(activityRest.getClass());
    ReflectionTestUtils.setField(EntityBuilder.class, "activityManager", null);
    super.tearDown();
  }

  public void testPreviewSendsTheNewestRepliesOfTheLastTwoComments() throws Exception {
    ExoSocialActivity activity = createActivity();
    // Not in the preview, neither are its replies
    ExoSocialActivity oldComment = createComment(activity);
    createReplies(activity, oldComment, 3, i -> maryIdentity);
    ExoSocialActivity firstComment = createComment(activity);
    Thread.sleep(10); // NOSONAR Make sure that the comments have different dates
    ExoSocialActivity secondComment = createComment(activity);
    List<ExoSocialActivity> secondReplies = createReplies(activity, secondComment, 2, i -> johnIdentity);

    List<DataEntity> comments = getPreview(activity);
    assertEquals(4, comments.size());
    assertComment(comments.get(0), secondComment, 2, "1", false);
    assertReplies(comments.subList(1, 3), secondReplies);
    assertComment(comments.get(3), firstComment, 0, "0", false);
  }

  public void testPreviewSendsFiveRepliesAtMost() throws Exception {
    ExoSocialActivity activity = createActivity();
    ExoSocialActivity fiveRepliesComment = createComment(activity);
    List<ExoSocialActivity> fiveReplies = createReplies(activity, fiveRepliesComment, 5, i -> maryIdentity);
    ExoSocialActivity sixRepliesComment = createComment(activity);
    List<ExoSocialActivity> sixReplies = createReplies(activity, sixRepliesComment, 6, i -> i == 0 ? rootIdentity : maryIdentity);

    List<DataEntity> comments = getPreview(activity);
    assertEquals(12, comments.size());
    // The author of the reply which isn't sent is still counted
    assertComment(comments.get(0), sixRepliesComment, 6, "2", true);
    assertReplies(comments.subList(1, 6), sixReplies.subList(1, 6));
    assertComment(comments.get(6), fiveRepliesComment, 5, "1", false);
    assertReplies(comments.subList(7, 12), fiveReplies);
  }

  public void testPreviewKeepsTheCountAndAuthorsOfAllReplies() throws Exception {
    ExoSocialActivity activity = createActivity();
    ExoSocialActivity comment = createComment(activity);
    List<ExoSocialActivity> replies = createReplies(activity, comment, 40, i -> {
      if (i == 0) {
        return rootIdentity;
      } else if (i < 3) {
        return johnIdentity;
      } else if (i == 39) {
        return demoIdentity;
      }
      return maryIdentity;
    });

    List<DataEntity> comments = getPreview(activity);
    assertEquals(6, comments.size());
    assertComment(comments.get(0), comment, 40, "4", true);
    assertReplies(comments.subList(1, 6), replies.subList(35, 40));
    // A hidden reply is sent and counted as by the comments list
    assertEquals(replies.get(38).getId(), comments.get(4).get("id"));

    // The comments list keeps every reply and doesn't give the number
    CollectionEntity collection = (CollectionEntity) get("/comments?expand=subComments", activity);
    assertEquals(41, collection.getEntities().size());
    assertNull(((DataEntity) collection.getEntities().get(0)).get("subCommentsSize"));

    // Without the sub comments, the preview is the last comments alone
    List<DataEntity> commentsOnly = getComments(activity, "commentsPreview");
    assertEquals(1, commentsOnly.size());
    assertNull(commentsOnly.get(0).get("subCommentsSize"));
  }

  public void testPreviewOrdersRepliesPostedAtTheSameTimeById() throws Exception {
    // One previewed comment: its replies are read with one query
    ExoSocialActivity oneCommentActivity = createActivity();
    ExoSocialActivity comment = createComment(oneCommentActivity);
    List<ExoSocialActivity> replies = createReplies(oneCommentActivity, comment, 2, i -> maryIdentity);
    setSamePostedTime(replies);

    assertReplies(getPreview(oneCommentActivity).subList(1, 3), replies);

    // Two previewed comments: their replies are read with another one
    ExoSocialActivity twoCommentsActivity = createActivity();
    ExoSocialActivity firstComment = createComment(twoCommentsActivity);
    List<ExoSocialActivity> firstReplies = createReplies(twoCommentsActivity, firstComment, 2, i -> maryIdentity);
    Thread.sleep(10); // NOSONAR Make sure that the comments have different dates
    createComment(twoCommentsActivity);
    setSamePostedTime(firstReplies);

    assertReplies(getPreview(twoCommentsActivity).subList(2, 4), firstReplies);
  }

  public void testPreviewStatementsDoNotGrowWithTheNumberOfReplies() throws Exception {
    ExoSocialActivity shortActivity = createActivityWithTwoRepliedComments(6);
    ExoSocialActivity longActivity = createActivityWithTwoRepliedComments(40);
    // Fewer replies than are sent at most
    ExoSocialActivity fewRepliesActivity = createActivityWithTwoRepliedComments(2);
    // Loads what the first call of any activity loads once
    getPreview(createActivityWithTwoRepliedComments(6));

    clearCaches();
    long shortFirstCall = countStatements(shortActivity);
    long shortNextCall = countStatements(shortActivity);
    clearCaches();
    long longFirstCall = countStatements(longActivity);
    long longNextCall = countStatements(longActivity);
    log.info("Statements of a preview of 2 comments: 6 replies each {} then {}, 40 replies each {} then {}",
             shortFirstCall,
             shortNextCall,
             longFirstCall,
             longNextCall);

    assertTrue(longNextCall > 0);
    assertTrue(longFirstCall > longNextCall);
    assertEquals(shortFirstCall, longFirstCall);
    assertEquals(shortNextCall, longNextCall);
    // Fewer replies sent, as many statements: a reply sent isn't read from the
    // database again
    countStatements(fewRepliesActivity);
    assertEquals(longNextCall, countStatements(fewRepliesActivity));
  }

  public void testFirstPreviewReadsTheDisplayedRepliesTogether() throws Exception {
    ExoSocialActivity oneReplyActivity = createActivityWithTwoRepliedComments(1);
    ExoSocialActivity fiveRepliesActivity = createActivityWithTwoRepliedComments(5);
    ExoSocialActivity fortyRepliesActivity = createActivityWithTwoRepliedComments(40);
    ExoSocialActivity otherActivity = createActivityWithTwoRepliedComments(0);

    long oneReplyRead = countFirstRead(oneReplyActivity, otherActivity);
    long fiveRepliesRead = countFirstRead(fiveRepliesActivity, otherActivity);
    long fortyRepliesRead = countFirstRead(fortyRepliesActivity, otherActivity);
    log.info("Statements of the first preview of 2 comments: {} with 1 reply each, {} with 5, {} with 40",
             oneReplyRead,
             fiveRepliesRead,
             fortyRepliesRead);

    assertTrue("Statements: " + oneReplyRead, oneReplyRead <= 26);
    // Ten replies are sent with 5 replies as with 40
    assertTrue("Statements: " + fiveRepliesRead, fiveRepliesRead <= 50);
    assertEquals(fiveRepliesRead, fortyRepliesRead);
  }

  public void testRepliesReadTogetherKeepWhatTheyHold() throws Exception {
    ExoSocialActivity activity = createActivity();
    ExoSocialActivity comment = createComment(activity);
    Thread.sleep(10); // NOSONAR Make sure that the comments have different dates
    ExoSocialActivity secondComment = createComment(activity);
    ExoSocialActivity reply = createReply(activity, comment, "hello @john", Map.of("key", "value"));
    ExoSocialActivity deletedReply = createReply(activity, comment, "deleted", Map.of());
    ExoSocialActivity secondReply = createReply(activity, secondComment, "reply", Map.of("secondKey", "secondValue"));
    // As another request does it
    restartTransaction();
    activityManager.saveLike(activityManager.getActivity(secondReply.getId()), johnIdentity);
    getContainer().getComponentInstanceOfType(FavoriteService.class)
                  .createFavorite(new Favorite(ExoSocialActivityImpl.DEFAULT_ACTIVITY_METADATA_OBJECT_TYPE,
                                               reply.getId(),
                                               null,
                                               Long.parseLong(rootIdentity.getId())));
    activityManager.deleteComment(activity, deletedReply);
    clearCaches();
    restartTransaction();

    List<DataEntity> comments = getPreview(activity);

    assertEquals(List.of(secondComment.getId(), secondReply.getId(), comment.getId(), reply.getId()),
                 comments.stream().map(entity -> (String) entity.get("id")).toList());
    DataEntity replyEntity = comments.get(3);
    assertEquals("0", replyEntity.get("likesCount"));
    assertEquals(1, ((List<?>) replyEntity.get("mentions")).size());
    assertEquals("value", ((Map<?, ?>) replyEntity.get("templateParams")).get("key"));
    assertNull(((Map<?, ?>) replyEntity.get("templateParams")).get("secondKey"));
    assertTrue(((Map<?, ?>) replyEntity.get("metadatas")).containsKey("favorites"));
    DataEntity secondReplyEntity = comments.get(1);
    assertEquals("1", secondReplyEntity.get("likesCount"));
    assertEquals("false", secondReplyEntity.get("hasLiked"));
    assertEquals(0, ((List<?>) secondReplyEntity.get("mentions")).size());
    assertEquals("secondValue", ((Map<?, ?>) secondReplyEntity.get("templateParams")).get("secondKey"));
    assertNull(secondReplyEntity.get("metadatas"));
  }

  public void testAReplyInCacheIsNotReadAgain() throws Exception {
    ExoSocialActivity activity = createActivity();
    ExoSocialActivity comment = createComment(activity);
    List<ExoSocialActivity> replies = createReplies(activity, comment, 2, i -> maryIdentity);
    clearCaches();
    restartTransaction();
    getContainer().getComponentInstanceOfType(ActivityStorage.class).getActivity(replies.get(0).getId());

    // What is read from the database is processed
    Set<String> readFromDatabase = ConcurrentHashMap.newKeySet();
    BaseActivityProcessorPlugin processor = new BaseActivityProcessorPlugin(new InitParams()) {
      @Override
      public void processActivity(ExoSocialActivity read) {
        readFromDatabase.add(read.getId());
      }
    };
    processor.setName("recordingProcessor");
    RDBMSActivityStorageImpl databaseStorage = getContainer().getComponentInstanceOfType(RDBMSActivityStorageImpl.class);
    databaseStorage.getActivityProcessors().add(processor);
    try {
      assertReplies(getPreview(activity).subList(1, 3), replies);
    } finally {
      databaseStorage.getActivityProcessors().remove(processor);
    }
    assertTrue(readFromDatabase.contains(replies.get(1).getId()));
    assertFalse(readFromDatabase.contains(replies.get(0).getId()));
  }

  /**
   * Counts the statements of a preview read from the database, once what any
   * first read loads has been loaded by the preview of another activity
   */
  private long countFirstRead(ExoSocialActivity activity, ExoSocialActivity otherActivity) throws Exception {
    clearCaches();
    countStatements(otherActivity);
    return countStatements(activity);
  }

  private ExoSocialActivity createReply(ExoSocialActivity activity,
                                        ExoSocialActivity comment,
                                        String title,
                                        Map<String, String> templateParams) {
    ExoSocialActivity reply = new ExoSocialActivityImpl();
    reply.setTitle(title);
    reply.setUserId(maryIdentity.getId());
    reply.setParentCommentId(comment.getId());
    reply.setTemplateParams(new HashMap<>(templateParams));
    activityManager.saveComment(activity, reply);
    return reply;
  }

  /**
   * Gives two replies the same date, the first one being written last, so that
   * the order in which they are stored isn't the one of their identifiers
   */
  private void setSamePostedTime(List<ExoSocialActivity> replies) {
    ActivityDAO activityDAO = getContainer().getComponentInstanceOfType(ActivityDAO.class);
    Date postedTime = new Date();
    for (ExoSocialActivity reply : List.of(replies.get(1), replies.get(0))) {
      ActivityEntity entity = activityDAO.find(Long.valueOf(reply.getId().replace(RDBMSActivityStorageImpl.COMMENT_PREFIX, "")));
      entity.setPosted(postedTime);
      activityDAO.update(entity);
      // One transaction each, so that the writes are done in this order
      restartTransaction();
    }
  }

  private ExoSocialActivity createActivityWithTwoRepliedComments(int replies) {
    ExoSocialActivity activity = createActivity();
    for (int i = 0; i < 2; i++) {
      createReplies(activity, createComment(activity), replies, j -> maryIdentity);
    }
    return activity;
  }

  private long countStatements(ExoSocialActivity activity) throws Exception {
    Statistics statistics = getContainer().getComponentInstanceOfType(EntityManagerService.class)
                                          .getEntityManager()
                                          .getEntityManagerFactory()
                                          .unwrap(SessionFactory.class)
                                          .getStatistics();
    statistics.setStatisticsEnabled(true);
    try {
      // The call starts with nothing loaded in its session
      restartTransaction();
      statistics.clear();
      getPreview(activity);
      return statistics.getPrepareStatementCount();
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }

  private void clearCaches() {
    getContainer().getComponentInstanceOfType(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);
  }

  private ExoSocialActivity createActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activity");
    activityManager.saveActivityNoReturn(rootIdentity, activity);
    return activity;
  }

  private ExoSocialActivity createComment(ExoSocialActivity activity) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(maryIdentity.getId());
    activityManager.saveComment(activity, comment);
    return comment;
  }

  /**
   * @return the replies saved, the hidden one being the last but one
   */
  private List<ExoSocialActivity> createReplies(ExoSocialActivity activity,
                                                ExoSocialActivity comment,
                                                int number,
                                                IntFunction<Identity> poster) {
    List<ExoSocialActivity> replies = new ArrayList<>();
    for (int i = 0; i < number; i++) {
      ExoSocialActivity reply = new ExoSocialActivityImpl();
      reply.setTitle("reply " + i);
      reply.setUserId(poster.apply(i).getId());
      reply.setParentCommentId(comment.getId());
      reply.isHidden(number > 1 && i == number - 2);
      activityManager.saveComment(activity, reply);
      replies.add(reply);
    }
    return replies;
  }

  private List<DataEntity> getPreview(ExoSocialActivity activity) throws Exception {
    return getComments(activity, PREVIEW_EXPAND);
  }

  @SuppressWarnings("unchecked")
  private List<DataEntity> getComments(ExoSocialActivity activity, String expand) throws Exception {
    DataEntity activityEntity = (DataEntity) get("?expand=" + expand, activity);
    return (List<DataEntity>) activityEntity.get("comments");
  }

  private Object get(String path, ExoSocialActivity activity) throws Exception {
    ContainerResponse response = service("GET", getURLResource("activities/" + activity.getId() + path), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    return response.getEntity();
  }

  private void assertComment(DataEntity comment,
                             ExoSocialActivity expected,
                             int replies,
                             String authors,
                             boolean hasCommented) {
    assertEquals(expected.getId(), comment.get("id"));
    assertEquals(replies, comment.get("subCommentsSize"));
    assertEquals(authors, comment.get("commentsCount"));
    assertEquals(String.valueOf(hasCommented), comment.get("hasCommented"));
  }

  private void assertReplies(List<DataEntity> replies, List<ExoSocialActivity> expected) {
    assertEquals(expected.stream().map(ExoSocialActivity::getId).toList(),
                 replies.stream().map(reply -> (String) reply.get("id")).toList());
  }

}
