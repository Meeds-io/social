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
package org.exoplatform.social.core.jpa.storage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.slf4j.LoggerFactory;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.storage.cache.model.key.ActivityKey;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.persistence.EntityManager;

/**
 * The comments of a post read through the cache, compared with the same read of
 * the database storage
 */
public class ActivityCommentsReadTest extends AbstractCoreTest {

  private ActivityStorage databaseStorage;

  private Statistics      statistics;

  private Identity        poster;

  private long            postedTime = 1700000000000L;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    databaseStorage = getService(RDBMSActivityStorageImpl.class);
    poster = createIdentity("john");
    statistics = getService(EntityManagerService.class).getEntityManager()
                                                       .getEntityManagerFactory()
                                                       .unwrap(SessionFactory.class)
                                                       .getStatistics();
    statistics.setStatisticsEnabled(true);
  }

  @Override
  protected void tearDown() throws Exception {
    statistics.setStatisticsEnabled(false);
    super.tearDown();
  }

  public void testSecondReadOfCommentsReadsTheirKeysOnly() {
    ExoSocialActivity activity = createPost();
    createComments(activity, 10, 0);

    assertSecondRead(activity, true, false, 2);
    assertSecondRead(activity, true, true, 2);
    assertSecondRead(activity, false, false, 1);
  }

  public void testSecondReadOfCommentsAndRepliesReadsTheirKeysOnly() {
    ExoSocialActivity activity = createPost();
    List<ExoSocialActivity> comments = createComments(activity, 10, 5);

    assertSecondRead(activity, true, false, 2);
    assertSecondRead(activity, true, true, 2);
    assertSecondRead(activity, false, false, 1);

    ExoSocialActivity comment = comments.get(0);
    List<String> replies = ids(activityStorage.getSubComments(comment));
    assertEquals(5, replies.size());
    List<String> read = new ArrayList<>();
    assertEquals(1, countStatements(() -> read.addAll(ids(activityStorage.getSubComments(comment)))));
    assertEquals(replies, read);
  }

  public void testSameCommentsInTheSameOrderAsTheDatabaseStorage() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity first = createComment(activity, null, 1000);
    ExoSocialActivity second = createComment(activity, null, 2000);
    ExoSocialActivity sameTimeAsSecond = createComment(activity, null, 2000);
    ExoSocialActivity last = createComment(activity, null, 3000);
    ExoSocialActivity oldest = createComment(activity, null, 500);
    createComment(activity, first, 5000);
    createComment(activity, first, 5000);
    createComment(activity, first, 6000);
    createComment(activity, second, 4000);
    createComment(activity, sameTimeAsSecond, 4000);
    createComment(activity, sameTimeAsSecond, 7000);
    createComment(activity, last, 1500);
    restartTransaction();

    int[][] pages = { { 0, 10 }, { 0, 3 }, { 2, 3 }, { 3, 10 }, { 0, 0 } };
    for (boolean sortDescending : new boolean[] { false, true }) {
      for (boolean loadSubComments : new boolean[] { false, true }) {
        for (int[] page : pages) {
          String read = "offset %s, limit %s, replies %s, descending %s".formatted(page[0],
                                                                                    page[1],
                                                                                    loadSubComments,
                                                                                    sortDescending);
          List<String> expected = ids(databaseStorage.getComments(activity, loadSubComments, page[0], page[1], sortDescending));
          assertFalse(read, expected.isEmpty());
          restartTransaction();
          assertEquals(read,
                       expected,
                       ids(activityStorage.getComments(activity, loadSubComments, page[0], page[1], sortDescending)));
        }
      }
    }
    assertEquals(12, activityStorage.getComments(activity, true, 0, 10, false).size());
    for (ExoSocialActivity comment : List.of(first, sameTimeAsSecond, oldest)) {
      assertEquals(ids(databaseStorage.getSubComments(comment)), ids(activityStorage.getSubComments(comment)));
    }
  }

  public void testCommentsMissingFromCacheAreLoadedTogether() {
    ExoSocialActivity activity = createPost();
    createComments(activity, 10, 3);
    List<String> expected = readIds(activity);
    assertEquals(40, expected.size());

    expected.forEach(this::evict);
    long databaseRead = countStatements(() -> databaseStorage.getComments(activity, true, 0, 10, false));
    expected.forEach(this::evict);
    List<String> read = new ArrayList<>();
    long allMissing = countStatements(() -> read.addAll(readIds(activity)));
    assertEquals(expected, read);
    // One statement more than the database storage: the keys, read before the
    // comments that the cache doesn't hold are loaded together
    assertTrue("database: " + databaseRead + ", all missing: " + allMissing, allMissing <= databaseRead + 1);

    evict(expected.get(1));
    read.clear();
    long oneMissing = countStatements(() -> read.addAll(readIds(activity)));
    assertEquals(expected, read);
    assertTrue("database: " + databaseRead + ", one missing: " + oneMissing, oneMissing < databaseRead / 2);
  }

  public void testRepliesMissingFromCacheAreLoadedWithTheCommentsTheyAnswer() {
    ExoSocialActivity activity = createPost();
    Set<String> comments = new HashSet<>(ids(createComments(activity, 10, 3)));
    List<String> expected = readIds(activity);
    expected.stream().filter(id -> !comments.contains(id)).forEach(this::evict);

    List<String> read = new ArrayList<>();
    countStatements(() -> read.addAll(readIds(activity)));

    assertEquals(expected, read);
    // The comments answered come with their replies, the post alone is loaded on its own
    long loadedOneByOne = statistics.getEntityStatistics(ActivityEntity.class.getName()).getFetchCount();
    assertTrue("activities loaded one by one: " + loadedOneByOne, loadedOneByOne <= 1);
  }

  public void testNextReadFollowsTheChanges() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity comment = createComment(activity, null);
    ExoSocialActivity reply = createComment(activity, comment);
    assertEquals(List.of(comment.getId(), reply.getId()), readIds(activity));

    ExoSocialActivity added = createComment(activity, null);
    assertEquals(List.of(comment.getId(), reply.getId(), added.getId()), readIds(activity));

    restartTransaction();
    ExoSocialActivity edited = activityStorage.getActivity(comment.getId());
    edited.setTitle("edited");
    activityStorage.saveComment(activity, edited);
    restartTransaction();
    assertEquals("edited", activityStorage.getComments(activity, true, 0, 10, false).get(0).getTitle());

    activityStorage.deleteComment(activity.getId(), reply.getId());
    restartTransaction();
    assertEquals(List.of(comment.getId(), added.getId()), readIds(activity));

    // A comment deleted after its identifier was read
    assertEquals(List.of(comment.getId()),
                 ids(activityStorage.getActivities(List.of(reply.getId(), comment.getId()))));
  }

  public void testCommentsPostedAtTheSameTimeAreOrderedByTheirIds() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity first = createComment(activity, null);
    ExoSocialActivity second = createComment(activity, null);
    ExoSocialActivity firstReply = createComment(activity, first);
    ExoSocialActivity secondReply = createComment(activity, first);
    ExoSocialActivity replyOfSecond = createComment(activity, second);
    setPostedTime(postedTime, first, second, firstReply, secondReply, replyOfSecond);

    List<String> firstThread = List.of(first.getId(), firstReply.getId(), secondReply.getId());
    List<String> secondThread = List.of(second.getId(), replyOfSecond.getId());
    for (ActivityStorage storage : List.of(databaseStorage, activityStorage)) {
      assertThreads(storage, activity, false, firstThread, secondThread);
      assertThreads(storage, activity, true, secondThread, firstThread);
    }
    assertEquals(List.of(firstReply.getId(), secondReply.getId()), ids(activityStorage.getSubComments(first)));
  }

  public void testChangingAReadCommentLeavesTheCachedOne() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(poster.getId());
    comment.setPosterId(poster.getId());
    comment.setTemplateParams(new HashMap<>(Map.of("key", "value")));
    activityStorage.saveComment(activity, comment);
    evict(comment.getId());
    restartTransaction();

    activityStorage.getComments(activity, false, 0, 10, false).get(0).getTemplateParams().put("key", "translated");

    assertEquals("value",
                 activityStorage.getComments(activity, false, 0, 10, false).get(0).getTemplateParams().get("key"));
  }

  public void testGroupedReadOfPostsAndComments() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity comment = createComment(activity, null);
    ExoSocialActivity reply = createComment(activity, comment);
    List<String> asked = List.of(reply.getId(), activity.getId(), comment.getId());
    clearActivityCache();
    restartTransaction();

    List<ExoSocialActivity> read = activityStorage.getActivities(asked);
    assertEquals(asked, ids(read));
    assertTrue(read.get(0).isComment());
    assertEquals(comment.getId(), read.get(0).getParentCommentId());
    assertEquals(activity.getId(), read.get(0).getParentId());
    assertFalse(read.get(1).isComment());
    assertTrue(read.get(2).isComment());

    assertEquals(asked, ids(activityStorage.getActivities(asked)));
    assertTrue(activityStorage.getActivity(comment.getId()).isComment());

    // A comment asked by its number
    evict(comment.getId());
    assertEquals(List.of(comment.getId()),
                 ids(activityStorage.getActivities(List.of(String.valueOf(entityId(comment))))));
  }

  public void testActivitiesReadTogetherReadEachOfTheirCollectionsOnce() {
    ExoSocialActivity activity = createPost();
    ExoSocialActivity otherActivity = createPost();
    List<String> asked = List.of(activity.getId(),
                                 otherActivity.getId(),
                                 createComment(activity, null).getId(),
                                 createComment(activity, null).getId());
    clearActivityCache();

    List<String> read = new ArrayList<>();
    List<String> statements = sqlStatements(() -> read.addAll(ids(activityStorage.getActivities(asked))));

    assertEquals(asked, read);
    for (String table : List.of("SOC_ACTIVITY_LIKERS",
                                "SOC_ACTIVITY_TEMPLATE_PARAMS",
                                "SOC_MENTIONS",
                                "SOC_ACTIVITY_CATEGORIES")) {
      assertEquals(table, 1, statements.stream().filter(statement -> statement.contains(" from " + table + " ")).count());
    }
  }

  private List<String> sqlStatements(Runnable read) {
    // No entity of a previous read is kept
    restartTransaction();
    Logger logger = (Logger) LoggerFactory.getLogger("org.hibernate.SQL");
    Level level = logger.getLevel();
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    logger.setLevel(Level.DEBUG);
    try {
      read.run();
    } finally {
      logger.setLevel(level);
      logger.detachAppender(appender);
      appender.stop();
    }
    return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
  }

  private void assertSecondRead(ExoSocialActivity activity,
                                boolean loadSubComments,
                                boolean sortDescending,
                                long expectedStatements) {
    List<String> first = ids(activityStorage.getComments(activity, loadSubComments, 0, 10, sortDescending));
    assertFalse(first.isEmpty());
    List<String> second = new ArrayList<>();
    assertEquals(expectedStatements,
                 countStatements(() -> second.addAll(ids(activityStorage.getComments(activity,
                                                                                     loadSubComments,
                                                                                     0,
                                                                                     10,
                                                                                     sortDescending)))));
    assertEquals(first, second);
  }

  private long countStatements(Runnable read) {
    // No entity of a previous read is kept
    restartTransaction();
    statistics.clear();
    read.run();
    return statistics.getPrepareStatementCount();
  }

  private ExoSocialActivity createPost() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("post");
    activityStorage.saveActivity(poster, activity);
    return activity;
  }

  private List<ExoSocialActivity> createComments(ExoSocialActivity activity, int numberOfComments, int numberOfReplies) {
    List<ExoSocialActivity> comments = new ArrayList<>();
    for (int i = 0; i < numberOfComments; i++) {
      ExoSocialActivity comment = createComment(activity, null);
      for (int j = 0; j < numberOfReplies; j++) {
        createComment(activity, comment);
      }
      comments.add(comment);
    }
    restartTransaction();
    return comments;
  }

  private ExoSocialActivity createComment(ExoSocialActivity activity, ExoSocialActivity parentComment) {
    postedTime += 1000;
    return createComment(activity, parentComment, postedTime);
  }

  private ExoSocialActivity createComment(ExoSocialActivity activity, ExoSocialActivity parentComment, long time) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(poster.getId());
    comment.setPosterId(poster.getId());
    if (parentComment != null) {
      comment.setParentCommentId(parentComment.getId());
    }
    activityStorage.saveComment(activity, comment);

    ActivityDAO activityDAO = getService(ActivityDAO.class);
    ActivityEntity entity = activityDAO.find(entityId(comment));
    entity.setPosted(new Date(time));
    activityDAO.update(entity);
    evict(comment.getId());
    return comment;
  }

  /**
   * Gives the comments the same posted time, by a query
   */
  private void setPostedTime(long time, ExoSocialActivity... comments) {
    restartTransaction();
    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    entityManager.getTransaction().begin();
    int updated = entityManager.createQuery("UPDATE SocActivity a SET a.posted = :posted WHERE a.id IN :ids")
                               .setParameter("posted", time)
                               .setParameter("ids", Arrays.stream(comments).map(ActivityCommentsReadTest::entityId).toList())
                               .executeUpdate();
    entityManager.getTransaction().commit();
    assertEquals(comments.length, updated);
    restartTransaction();
  }

  private void assertThreads(ActivityStorage storage,
                             ExoSocialActivity activity,
                             boolean sortDescending,
                             List<String> firstPage,
                             List<String> secondPage) {
    String read = "%s, descending %s".formatted(storage.getClass().getSimpleName(), sortDescending);
    assertEquals(read,
                 Stream.concat(firstPage.stream(), secondPage.stream()).toList(),
                 readPage(storage, activity, true, 0, 10, sortDescending));
    assertEquals(read, firstPage, readPage(storage, activity, true, 0, 1, sortDescending));
    assertEquals(read, secondPage, readPage(storage, activity, true, 1, 1, sortDescending));
    assertEquals(read, firstPage.subList(0, 1), readPage(storage, activity, false, 0, 1, sortDescending));
    assertEquals(read, secondPage.subList(0, 1), readPage(storage, activity, false, 1, 1, sortDescending));
  }

  private List<String> readPage(ActivityStorage storage,
                                ExoSocialActivity activity,
                                boolean loadSubComments,
                                int offset,
                                int limit,
                                boolean sortDescending) {
    restartTransaction();
    return ids(storage.getComments(activity, loadSubComments, offset, limit, sortDescending));
  }

  private static long entityId(ExoSocialActivity comment) {
    return Long.parseLong(comment.getId().substring(RDBMSActivityStorageImpl.COMMENT_PREFIX.length()));
  }

  private List<String> readIds(ExoSocialActivity activity) {
    return ids(activityStorage.getComments(activity, true, 0, 10, false));
  }

  private static List<String> ids(List<ExoSocialActivity> activities) {
    return activities.stream().map(ExoSocialActivity::getId).toList();
  }

  private void evict(String activityId) {
    getService(SocialStorageCacheService.class).getActivityCache().remove(new ActivityKey(activityId));
  }

  private void clearActivityCache() {
    getService(SocialStorageCacheService.class).getActivityCache().clearCache();
  }

}
