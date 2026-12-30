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

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.social.core.BaseActivityProcessorPlugin;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.cache.CachedActivityStorage;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.storage.cache.model.data.ActivityData;
import org.exoplatform.social.core.storage.cache.model.key.ActivityKey;

import jakarta.persistence.EntityManager;

/**
 * The numbers of comments of a post, kept with the post in cache
 */
public class ActivityCommentCountsTest extends AbstractCoreTest {

  private ActivityStorage databaseStorage;

  private Statistics      statistics;

  private Identity        poster;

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

  public void testNumbersOfAPostInCacheAreReadWithoutAStatement() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity comment = createComment(post, null);
    createComment(post, comment);
    createComment(post, comment);
    createComment(post, null);
    evict(post.getId());
    restartTransaction();
    // A stream page reads identifiers, loads each of its posts, then asks their
    // numbers
    assertTrue(activityStorage.getActivitiesByFilter(poster, new ActivityFilter(), 0, 10)
                              .stream()
                              .anyMatch(activity -> post.getId().equals(activity.getId())));

    int[] numbers = new int[2];
    for (int read = 0; read < 2; read++) {
      assertEquals(0, countStatements(() -> {
        numbers[0] = activityManager.getCommentsWithListAccess(post, true).getSize();
        numbers[1] = activityManager.getNumberOfAllComments(post.getId());
      }));
      assertEquals(2, numbers[0]);
      assertEquals(4, numbers[1]);
    }
    assertEquals(Integer.valueOf(2), activityStorage.getActivity(post.getId()).getDirectCommentsCount());
  }

  public void testNumbersOfAPostNotInCacheAreCountedWithoutLoadingIt() {
    ExoSocialActivity post = createPost();
    createComment(post, createComment(post, null));
    evict(post.getId());

    int[] numbers = new int[2];
    assertEquals(2, countStatements(() -> {
      numbers[0] = activityStorage.getNumberOfComments(post);
      numbers[1] = activityStorage.getNumberOfAllComments(post.getId());
    }));
    assertEquals(1, numbers[0]);
    assertEquals(2, numbers[1]);
    assertNull(getService(SocialStorageCacheService.class).getActivityCache().get(new ActivityKey(post.getId())));
  }

  public void testNumbersFollowEachChange() {
    ExoSocialActivity post = createPost();
    assertNumbers(post, 0, 0);
    ExoSocialActivity comment = createComment(post, null);
    assertNumbers(post, 1, 1);
    ExoSocialActivity reply = createComment(post, comment);
    assertNumbers(post, 1, 2);
    createComment(post, comment);
    assertNumbers(post, 1, 3);
    ExoSocialActivity other = createComment(post, null);
    assertNumbers(post, 2, 4);
    activityStorage.deleteComment(post.getId(), reply.getId());
    assertNumbers(post, 2, 3);
    // With its remaining reply
    activityStorage.deleteComment(post.getId(), comment.getId());
    assertNumbers(post, 1, 1);
    activityStorage.deleteActivity(other.getId());
    assertNumbers(post, 0, 0);
  }

  public void testACommentReadByItsNumberFollowsItsWrites() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity comment = createComment(post, null);
    String number = String.valueOf(entityId(comment));
    assertEquals("comment", activityStorage.getActivity(number).getTitle());

    ExoSocialActivity edited = activityStorage.getActivity(comment.getId());
    edited.setTitle("updated");
    activityStorage.updateActivity(edited);
    assertEquals("updated", activityStorage.getActivity(number).getTitle());

    edited.setTitle("saved");
    activityStorage.saveComment(post, edited);
    assertEquals("saved", activityStorage.getActivity(number).getTitle());

    activityStorage.deleteComment(post.getId(), comment.getId());
    assertNull(activityStorage.getActivity(number));
  }

  public void testTheRepliesDeletedWithACommentLeaveTheCache() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity comment = createComment(post, null);
    ExoSocialActivity reply = createComment(post, comment);
    String number = String.valueOf(entityId(reply));
    assertNotNull(activityStorage.getActivity(reply.getId()));
    assertNotNull(activityStorage.getActivity(number));

    activityStorage.deleteComment(post.getId(), comment.getId());
    assertNull(activityStorage.getActivity(reply.getId()));
    assertNull(activityStorage.getActivity(number));
    assertFalse(activityStorage.isActivityExists(reply.getId()));
  }

  public void testReplyToACommentOfAnotherPostCountsThere() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity otherPost = createPost();
    ExoSocialActivity comment = createComment(otherPost, null);
    assertNumbers(post, 0, 0);
    assertNumbers(otherPost, 1, 1);

    createComment(post, comment);
    assertNumbers(post, 0, 0);
    assertNumbers(otherPost, 1, 2);
  }

  public void testDeletionGivenAnotherPostChangesTheNumbersOfTheCommentsPost() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity otherPost = createPost();
    ExoSocialActivity comment = createComment(otherPost, null);
    createComment(otherPost, comment);
    assertNumbers(otherPost, 1, 2);

    activityStorage.deleteComment(post.getId(), comment.getId());
    assertNumbers(otherPost, 0, 0);
  }

  public void testCommentSavedThroughAnotherPostChangesBothPosts() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity otherPost = createPost();
    ExoSocialActivity comment = createComment(post, null);
    assertNumbers(post, 1, 1);
    assertNumbers(otherPost, 0, 0);

    restartTransaction();
    activityStorage.saveComment(otherPost, activityStorage.getActivity(comment.getId()));
    assertNumbers(post, 0, 0);
    assertNumbers(otherPost, 1, 1);
  }

  public void testNumberOfRepliesOfACommentFollowsTheChanges() {
    ExoSocialActivity post = createPost();
    ExoSocialActivity comment = createComment(post, null);
    ExoSocialActivity reply = createComment(post, comment);
    assertReplies(comment, 1);
    createComment(post, comment);
    assertReplies(comment, 2);
    activityStorage.deleteComment(post.getId(), reply.getId());
    assertReplies(comment, 1);

    // A comment read by a list carries no number either
    restartTransaction();
    assertNull(databaseStorage.getActivities(List.of(comment.getId())).get(0).getDirectCommentsCount());
  }

  public void testACommentWrittenWhileAPosterListIsReadIsCounted() throws Exception {
    ExoSocialActivity older = createPost();
    ExoSocialActivity post = createPost();
    createComment(post, null);
    // The post is in cache with its number, the older one is read by the list
    assertNumbers(post, 1, 1);
    evict(older.getId());
    restartTransaction();

    writeWhileProcessed(older,
                        () -> createComment(post, null),
                        () -> activityStorage.getActivitiesByPoster(poster, 0, 10));

    assertNumbers(post, 2, 2);
  }

  public void testACommentWrittenWhileActivitiesAreReadByIdentifiersIsCounted() throws Exception {
    ExoSocialActivity post = createPost();
    createComment(post, null);
    evict(post.getId());
    restartTransaction();

    writeWhileProcessed(post,
                        () -> createComment(post, null),
                        () -> activityStorage.getActivities(List.of(post.getId())));

    assertNumbers(post, 2, 2);
  }

  public void testAPostLoadedInsideATransactionKeepsNoNumber() {
    ExoSocialActivity post = createPost();
    createComment(post, null);
    evict(post.getId());
    restartTransaction();

    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    entityManager.getTransaction().begin();
    try {
      activityStorage.getActivity(post.getId());
    } finally {
      entityManager.getTransaction().commit();
    }
    assertNull(cached(post).getDirectCommentsCount());

    evict(post.getId());
    restartTransaction();
    activityStorage.getActivity(post.getId());
    assertEquals(Integer.valueOf(1), cached(post).getDirectCommentsCount());
  }

  public void testACommentOfACallersTransactionIsCountedOnceCommitted() {
    ExoSocialActivity post = createPost();
    createComment(post, null);
    assertNumbers(post, 1, 1);
    // What a reader loading the post before the commit keeps, put back here as
    // that reader would keep it
    ActivityData beforeCommit = cached(post);
    restartTransaction();

    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    entityManager.getTransaction().begin();
    try {
      createComment(post, null);
      getService(SocialStorageCacheService.class).getActivityCache().put(new ActivityKey(post.getId()), beforeCommit);
    } finally {
      entityManager.getTransaction().commit();
    }

    assertNumbers(post, 2, 2);
  }

  /**
   * The identifiers of the comments and authors kept with a post are read
   * without loading the comments, and are those that loading them gave
   */
  public void testIdentifiersOfCommentsAndAuthorsAreInTheOrderOfTheirDates() {
    Identity mary = createIdentity("mary");
    Identity demo = createIdentity("demo");
    ExoSocialActivity post = createPost();
    ExoSocialActivity first = createComment(post, null, mary);
    ExoSocialActivity second = createComment(post, null, demo);
    ExoSocialActivity sameTimeAsFirst = createComment(post, null, poster);
    ExoSocialActivity reply = createComment(post, first, demo);
    ExoSocialActivity secondReply = createComment(post, first, mary);
    setPostedTime(2000, first, sameTimeAsFirst);
    setPostedTime(1000, second);
    setPostedTime(500, reply);
    setPostedTime(3000, secondReply);

    List<ActivityEntity> loaded = loadCommentsAndReplies(post);
    List<String> expectedIds = loaded.stream()
                                     .map(comment -> RDBMSActivityStorageImpl.COMMENT_PREFIX + comment.getId())
                                     .toList();
    List<String> expectedPosters = loaded.stream().map(ActivityEntity::getPosterId).distinct().toList();
    assertEquals(List.of(reply.getId(), second.getId(), first.getId(), sameTimeAsFirst.getId(), secondReply.getId()),
                 expectedIds);
    assertEquals(List.of(demo.getId(), mary.getId(), poster.getId()), expectedPosters);
    evict(post.getId());
    restartTransaction();

    ExoSocialActivity read = databaseStorage.getActivity(post.getId());
    assertEquals(expectedIds, Arrays.asList(read.getReplyToId()));
    assertEquals(expectedPosters, Arrays.asList(read.getCommentedIds()));
    assertEquals(Integer.valueOf(3), read.getDirectCommentsCount());
  }

  public void testCommentsCountedWhileThePostIsLoadedDoNotLoadItAgain() throws Exception {
    ExoSocialActivity post = createPost();
    createComment(post, null);
    evict(post.getId());
    restartTransaction();

    List<Integer> counted = new CopyOnWriteArrayList<>();
    BaseActivityProcessorPlugin processor = new BaseActivityProcessorPlugin(new InitParams()) {
      @Override
      public void processActivity(ExoSocialActivity activity) {
        // As the news processor does for the post it is given
        if (!activity.isComment() && post.getId().equals(activity.getId())) {
          counted.add(activityManager.getCommentsWithListAccess(activity, true).getSize());
        }
      }
    };
    processor.setName("countingProcessor");
    databaseStorage.getActivityProcessors().add(processor);
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      ExoContainer container = getContainer();
      Future<String> read = executor.submit(() -> {
        ExoContainerContext.setCurrentContainer(container);
        RequestLifeCycle.begin(container);
        try {
          return activityStorage.getActivity(post.getId()).getId();
        } finally {
          RequestLifeCycle.end();
        }
      });
      assertEquals(post.getId(), read.get(30, TimeUnit.SECONDS));
    } finally {
      executor.shutdownNow();
      databaseStorage.getActivityProcessors().remove(processor);
    }
    assertEquals(List.of(1), counted);
  }

  public void testAPostLoadedWhileACommentIsWrittenDoesNotKeepItsFormerNumbers() throws Exception {
    ExoSocialActivity post = createPost();
    createComment(post, null);

    ExoSocialActivity former = writeWhilePostIsLoaded(post, false, () -> createComment(post, null));

    assertEquals(Integer.valueOf(1), former.getDirectCommentsCount());
    assertNumbers(post, 2, 2);
  }

  public void testALoadEndingAsThePostLeavesTheCacheKeepsNothingOfIt() throws Exception {
    // A write removes each post from the cache once: the load has to be
    // forgotten before that removal, not after it
    ExoSocialActivity post = createPost();
    ExoSocialActivity comment = createComment(post, null);
    ExoSocialActivity otherPost = createPost();

    ExoSocialActivity former = writeWhilePostIsLoaded(post, true, () -> createComment(otherPost, comment));

    assertEquals(1, former.getReplyToId().length);
    assertNumbers(post, 1, 2);
  }

  /**
   * Loads a post in another thread and holds that load once it has read the
   * numbers, then runs a write
   *
   * @param endsOnRemoval true to let the load end as soon as the write removes
   *          the post from the cache, false once the write is done
   * @return the post as the held load read it
   */
  private ExoSocialActivity writeWhilePostIsLoaded(ExoSocialActivity post,
                                                   boolean endsOnRemoval,
                                                   Runnable write) throws Exception {
    evict(post.getId());
    restartTransaction();

    CountDownLatch read = new CountDownLatch(1);
    CountDownLatch written = new CountDownLatch(1);
    AtomicBoolean held = new AtomicBoolean();
    BaseActivityProcessorPlugin processor = new BaseActivityProcessorPlugin(new InitParams()) {
      @Override
      public void processActivity(ExoSocialActivity activity) {
        if (post.getId().equals(activity.getId()) && held.compareAndSet(false, true)) {
          read.countDown();
          await(written);
        }
      }
    };
    processor.setName("holdingProcessor");
    databaseStorage.getActivityProcessors().add(processor);

    Field cacheField = CachedActivityStorage.class.getDeclaredField("exoActivityCache");
    cacheField.setAccessible(true);
    Object cache = cacheField.get(activityStorage);
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      ExoContainer container = getContainer();
      Future<ExoSocialActivity> load = executor.submit(() -> {
        ExoContainerContext.setCurrentContainer(container);
        RequestLifeCycle.begin(container);
        try {
          return activityStorage.getActivity(post.getId());
        } finally {
          RequestLifeCycle.end();
        }
      });
      assertTrue(read.await(30, TimeUnit.SECONDS));

      if (endsOnRemoval) {
        cacheField.set(activityStorage, endingLoadOnRemoval((ExoCache<?, ?>) cache, post, written, load));
      }
      write.run();
      written.countDown();
      return load.get(30, TimeUnit.SECONDS);
    } finally {
      written.countDown();
      executor.shutdownNow();
      cacheField.set(activityStorage, cache);
      databaseStorage.getActivityProcessors().remove(processor);
    }
  }

  private Object endingLoadOnRemoval(ExoCache<?, ?> cache,
                                     ExoSocialActivity post,
                                     CountDownLatch written,
                                     Future<?> load) {
    ActivityKey key = new ActivityKey(post.getId());
    return Proxy.newProxyInstance(ExoCache.class.getClassLoader(), new Class<?>[] { ExoCache.class }, (proxy, method, args) -> {
      Object result = method.invoke(cache, args);
      if (method.getName().equals("remove") && key.equals(args[0])) {
        written.countDown();
        load.get(30, TimeUnit.SECONDS);
      }
      return result;
    });
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(30, TimeUnit.SECONDS)) {
        throw new IllegalStateException("The write didn't end");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  /**
   * Asserts the numbers of a post in cache, as read by a stream, against the
   * database
   */
  private void assertNumbers(ExoSocialActivity post, int comments, int commentsAndReplies) {
    restartTransaction();
    activityStorage.getActivity(post.getId());
    assertEquals(comments, activityStorage.getNumberOfComments(post));
    assertEquals(commentsAndReplies, activityStorage.getNumberOfAllComments(post.getId()));
    assertEquals(comments, databaseStorage.getNumberOfComments(post));
    assertEquals(commentsAndReplies, databaseStorage.getNumberOfAllComments(post.getId()));
  }

  /**
   * Runs a read, during which a write made by another request happens while the
   * given post is processed
   */
  private void writeWhileProcessed(ExoSocialActivity processed, Runnable write, Runnable read) throws Exception {
    ExecutorService executor = Executors.newSingleThreadExecutor();
    ExoContainer container = getContainer();
    AtomicBoolean done = new AtomicBoolean();
    AtomicBoolean written = new AtomicBoolean();
    BaseActivityProcessorPlugin processor = new BaseActivityProcessorPlugin(new InitParams()) {
      @Override
      public void processActivity(ExoSocialActivity activity) {
        if (processed.getId().equals(activity.getId()) && done.compareAndSet(false, true)) {
          try {
            executor.submit(() -> {
              ExoContainerContext.setCurrentContainer(container);
              RequestLifeCycle.begin(container);
              try {
                write.run();
                written.set(true);
              } finally {
                RequestLifeCycle.end();
              }
            }).get(30, TimeUnit.SECONDS);
          } catch (Exception e) {
            throw new IllegalStateException(e);
          }
        }
      }
    };
    processor.setName("writingProcessor");
    databaseStorage.getActivityProcessors().add(processor);
    try {
      read.run();
    } finally {
      executor.shutdownNow();
      databaseStorage.getActivityProcessors().remove(processor);
    }
    assertTrue(written.get());
  }

  private ActivityData cached(ExoSocialActivity post) {
    return getService(SocialStorageCacheService.class).getActivityCache().get(new ActivityKey(post.getId()));
  }

  private void assertReplies(ExoSocialActivity comment, int replies) {
    restartTransaction();
    assertEquals(replies, activityStorage.getNumberOfComments(comment));
    assertEquals(replies, activityStorage.getNumberOfAllComments(comment.getId()));
    assertEquals(replies, databaseStorage.getNumberOfComments(comment));
    assertEquals(replies, databaseStorage.getNumberOfAllComments(comment.getId()));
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

  private ExoSocialActivity createComment(ExoSocialActivity activity, ExoSocialActivity parentComment) {
    return createComment(activity, parentComment, poster);
  }

  private ExoSocialActivity createComment(ExoSocialActivity activity,
                                          ExoSocialActivity parentComment,
                                          Identity author) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(author.getId());
    comment.setPosterId(author.getId());
    if (parentComment != null) {
      comment.setParentCommentId(parentComment.getId());
    }
    activityStorage.saveComment(activity, comment);
    return comment;
  }

  private void setPostedTime(long time, ExoSocialActivity... comments) {
    restartTransaction();
    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    entityManager.getTransaction().begin();
    int updated = entityManager.createQuery("UPDATE SocActivity a SET a.posted = :posted WHERE a.id IN :ids")
                               .setParameter("posted", time)
                               .setParameter("ids", Arrays.stream(comments).map(ActivityCommentCountsTest::entityId).toList())
                               .executeUpdate();
    entityManager.getTransaction().commit();
    assertEquals(comments.length, updated);
    restartTransaction();
  }

  /**
   * The comments and replies of a post, loaded whole, oldest first
   */
  private List<ActivityEntity> loadCommentsAndReplies(ExoSocialActivity post) {
    restartTransaction();
    return getService(EntityManagerService.class).getEntityManager()
                                                 .createQuery("SELECT a FROM SocActivity a "
                                                     + " WHERE a.parent.id = :activityId OR a.parent.parent.id = :activityId",
                                                              ActivityEntity.class)
                                                 .setParameter("activityId", Long.valueOf(post.getId()))
                                                 .getResultList()
                                                 .stream()
                                                 .sorted(Comparator.comparing(ActivityEntity::getPosted)
                                                                   .thenComparing(ActivityEntity::getId))
                                                 .toList();
  }

  private static long entityId(ExoSocialActivity comment) {
    return Long.parseLong(comment.getId().substring(RDBMSActivityStorageImpl.COMMENT_PREFIX.length()));
  }

  private void evict(String activityId) {
    getService(SocialStorageCacheService.class).getActivityCache().remove(new ActivityKey(activityId));
  }

}
