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
package org.exoplatform.social.core.jpa.storage.dao;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.storage.entity.ActivityCategoryEntity;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.jpa.storage.entity.StreamItemEntity;
import org.exoplatform.social.core.jpa.storage.entity.StreamType;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;

/**
 * The pages of an activity stream, compared with the whole stream read by one
 * query, on HSQLDB: the indexes that a query uses and the other databases aren't
 * covered here
 */
public class ActivityStreamPageTest extends AbstractCoreTest {

  private static final long          VIEWER      = 9000001L;

  private static final long          CONNECTION  = 9000002L;

  private static final long          STRANGER    = 9000003L;

  private static final long          SPACE       = 9000011L;

  private static final long          SPACE2      = 9000012L;

  private static final long          OTHER_SPACE = 9000013L;

  private static final List<String>  FOLLOWED    = ids(SPACE, SPACE2, VIEWER, CONNECTION);

  private static final List<String>  MY_SPACES   = ids(SPACE, SPACE2);

  private static final long          START       = 1700000000000L;

  private ActivityDAO                activityDAO;

  private Statistics                 statistics;

  private final List<ActivityEntity> newPosts    = new ArrayList<>();

  @Override
  public void setUp() throws Exception {
    super.setUp();
    activityDAO = getService(ActivityDAO.class);
    statistics = getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
  }

  @Override
  public void tearDown() throws Exception {
    statistics.setStatisticsEnabled(false);
    super.tearDown();
  }

  public void testEachPageOfEachFilter() {
    createRandomPosts();

    assertPages("home", posterFilter(VIEWER), FOLLOWED);
    assertPages("home, pinned first", showPinned(posterFilter(VIEWER)), FOLLOWED);
    assertPages("home, categories in", categories(posterFilter(VIEWER), List.of(1L, 2L), null), FOLLOWED);
    assertPages("home, categories out", categories(posterFilter(VIEWER), null, List.of(1L, 2L)), FOLLOWED);
    assertPages("home, categories in and out", categories(posterFilter(VIEWER), List.of(1L, 2L), List.of(3L)), FOLLOWED);
    assertPages("home, nobody followed", posterFilter(VIEWER), null);
    assertPages("spaces", new ActivityFilter(), MY_SPACES);
    assertPages("one of the spaces", new ActivityFilter(), ids(SPACE2));
    assertPages("no stream", new ActivityFilter(), null);
    assertPages("space", showPinned(spaceFilter(SPACE)), null);
    assertPages("second space", showPinned(spaceFilter(SPACE2)), null);
    assertPages("space, not pinned first", spaceFilter(SPACE), null);
    assertPages("space, categories in", categories(showPinned(spaceFilter(SPACE)), List.of(1L), null), null);
    assertPages("space, categories out", categories(showPinned(spaceFilter(SPACE)), null, List.of(1L)), null);
    assertPages("my posts in a space", showPinned(userFilter(spaceFilter(SPACE))), null);
    assertPages("my posts", userFilter(new ActivityFilter()), MY_SPACES);
    assertPages("my posts, no space", userFilter(new ActivityFilter()), null);
    assertPages("pinned posts", pinned(new ActivityFilter()), MY_SPACES);
  }

  public void testUserSeesOnlyPostsOfFollowedStreams() {
    // The poster of these two posts is followed, so that they have an item among
    // the newest ones of the followed streams
    ActivityEntity inOtherSpace = createSpacePost(OTHER_SPACE, CONNECTION, 90);
    ActivityEntity inStrangerStream = createUserPost(STRANGER, CONNECTION, 89);
    // This one has no such item
    ActivityEntity ofStranger = createUserPost(STRANGER, STRANGER, 88);
    ActivityEntity hidden = createSpacePost(SPACE, CONNECTION, 87);
    hidden.setHidden(true);

    ActivityEntity ofStrangerInSpace = createSpacePost(SPACE, STRANGER, 50);
    ActivityEntity ofConnection = createUserPost(CONNECTION, CONNECTION, 49);
    ActivityEntity mineInStrangerStream = createUserPost(STRANGER, VIEWER, 48);
    ActivityEntity mineInOtherSpace = createSpacePost(OTHER_SPACE, VIEWER, 47);
    ActivityEntity mine = createUserPost(VIEWER, VIEWER, 46);
    ActivityEntity comment = createSpacePost(SPACE, CONNECTION, 86);
    comment.setParent(mine);
    savePosts();

    List<String> visible = idsOf(ofStrangerInSpace, ofConnection, mineInStrangerStream, mine);
    assertEquals(visible, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 4));
    assertStatements(1);
    assertEquals(visible, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 20));
    assertEquals(visible, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 0));
    assertEquals(idsOf(ofStrangerInSpace),
                 activityDAO.getActivityIdsByFilter(showPinned(spaceFilter(SPACE)), null, 0, 1));
    statistics.clear();
    assertEquals(idsOf(mineInStrangerStream, mine), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), null, 0, 2));
    assertStatements(1);

    List<String> notVisible = idsOf(inOtherSpace, inStrangerStream, ofStranger, hidden, comment, mineInOtherSpace);
    for (int offset = 0; offset < 10; offset++) {
      List<String> page = activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, offset, 1);
      assertTrue("offset " + offset, page.stream().noneMatch(notVisible::contains));
    }
  }

  public void testSpaceStreamHoldsOnlyItsPosts() {
    ActivityEntity inOtherSpace = createSpacePost(OTHER_SPACE, CONNECTION, 90);
    addItem(inOtherSpace, StreamType.SPACE, SPACE, 90);
    ActivityEntity inSpace = createSpacePost(SPACE, CONNECTION, 50);
    savePosts();

    assertEquals(idsOf(inSpace), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 1));
    assertEquals(idsOf(inSpace), activityDAO.getActivityIdsByFilter(showPinned(spaceFilter(SPACE)), null, 0, 1));
    assertEquals(idsOf(inSpace), activityDAO.getActivityIdsByFilter(new ActivityFilter(), ids(SPACE), 0, 1));
    assertStatements(4);
  }

  public void testScheduledPostsOfSpace() {
    ActivityEntity published = createSpacePost(SPACE, CONNECTION, 90);
    ActivityEntity scheduled = createSpacePost(SPACE, CONNECTION, 50);
    scheduled.setHidden(true);
    scheduled.setPublicationStartTime(START);
    savePosts();

    ActivityFilter filter = spaceFilter(SPACE);
    filter.setScheduled(true);
    assertEquals(idsOf(scheduled), activityDAO.getActivityIdsByFilter(filter, null, 0, 1));
    assertEquals(idsOf(published), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 1));
  }

  public void testReactionsDoNotMovePost() {
    ActivityEntity post = createSpacePost(SPACE, VIEWER, 10);
    addItem(post, StreamType.LIKER, CONNECTION, 90);
    addItem(post, StreamType.COMMENTER, CONNECTION, 91);
    addItem(post, StreamType.MENTIONER, CONNECTION, 92);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 20);
    savePosts();

    assertEquals(idsOf(newest), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 1));
    assertStatements(1);
    assertEquals(idsOf(newest, post), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 0));
  }

  public void testPagesFollowOneOrderWhenPosterItemIsNewer() {
    List<ActivityEntity> posts = IntStream.range(0, 45).mapToObj(i -> createSpacePost(SPACE, VIEWER, 200 - 2 * i)).toList();
    // Its poster isn't followed: only the item of the connection gives its place
    ActivityEntity raised = createPost(OrganizationIdentityProvider.NAME, CONNECTION, STRANGER);
    addItem(raised, StreamType.POSTER, CONNECTION, 113);
    addItem(raised, StreamType.POSTER, STRANGER, 300);
    savePosts();

    List<String> expected = new ArrayList<>(idsOf(posts.toArray(ActivityEntity[]::new)));
    expected.add(44, String.valueOf(raised.getId()));
    assertPagesOf(expected, posterFilter(VIEWER));
  }

  public void testPostsPinnedAtTheSameDateFollowTheSameOrder() {
    ActivityEntity raised = createPost(OrganizationIdentityProvider.NAME, CONNECTION, STRANGER);
    addItem(raised, StreamType.POSTER, CONNECTION, 10);
    addItem(raised, StreamType.POSTER, STRANGER, 300);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 20);
    pin(raised, 1);
    pin(newest, 1);
    savePosts();

    ActivityFilter filter = showPinned(posterFilter(VIEWER));
    assertEquals(idsOf(newest, raised), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 0));
    assertEquals(idsOf(newest), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 1));
    assertEquals(idsOf(raised), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 1, 1));
  }

  public void testPostWithoutItemOfItsStreamComesLast() {
    ActivityEntity withoutItem = createPost(SpaceIdentityProvider.NAME, SPACE, STRANGER);
    addItem(withoutItem, StreamType.SPACE, STRANGER, 200);
    List<ActivityEntity> posts = IntStream.range(0, 45).mapToObj(i -> createSpacePost(SPACE, VIEWER, 100 - i)).toList();
    savePosts();

    List<String> expected = new ArrayList<>(idsOf(posts.toArray(ActivityEntity[]::new)));
    expected.add(String.valueOf(withoutItem.getId()));
    assertPagesOf(expected, posterFilter(VIEWER));
    assertPagesOf(expected, showPinned(posterFilter(VIEWER)));
  }

  public void testPostsOfTheSameDateComeFromTheLastCreated() {
    ActivityEntity first = createSpacePost(SPACE, VIEWER, 10);
    ActivityEntity second = createSpacePost(SPACE2, CONNECTION, 10);
    ActivityEntity third = createUserPost(VIEWER, VIEWER, 10);
    savePosts();

    List<String> expected = idsOf(third, second, first);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 3));
    assertStatements(1);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 0));
    assertEquals(idsOf(second), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 1, 1));
  }

  public void testManyItemsOfTheSameDate() {
    createSpacePost(SPACE, VIEWER, 10);
    createHiddenPost(300, 10);
    ActivityEntity last = createSpacePost(SPACE, VIEWER, 10);
    savePosts();

    assertEquals(idsOf(last), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 1));
    assertStatements(1);
  }

  public void testPostWithTwoItemDatesComesOnceAtTheNewest() {
    ActivityEntity oldest = createSpacePost(SPACE, VIEWER, 10);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 30);
    ActivityEntity twoDates = createSpacePost(SPACE, VIEWER, 20);
    addItem(twoDates, StreamType.SPACE, SPACE2, 40);
    savePosts();

    List<String> expected = idsOf(twoDates, newest, oldest);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 3));
    assertStatements(1);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 0));
    assertEquals(idsOf(newest, oldest), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 1, 2));
  }

  public void testPagesAroundThePinnedPosts() {
    List<ActivityEntity> posts = IntStream.range(0, 8).mapToObj(i -> createSpacePost(SPACE, VIEWER, 80 - i)).toList();
    pin(posts.get(5), 1);
    pin(posts.get(7), 3);
    pin(posts.get(2), 2);
    savePosts();
    List<String> expected = Arrays.stream(new int[] { 7, 2, 5, 0, 1, 3, 4, 6 })
                                  .mapToObj(i -> String.valueOf(posts.get(i).getId()))
                                  .toList();

    for (int offset = 0; offset < 8; offset++) {
      for (int limit = 1; limit <= 8 - offset; limit++) {
        assertEquals("offset " + offset + ", limit " + limit,
                     expected.subList(offset, offset + limit),
                     activityDAO.getActivityIdsByFilter(showPinned(spaceFilter(SPACE)), null, offset, limit));
        assertStatements(offset + limit <= 3 ? 1 : 2);
      }
    }
  }

  public void testPagesBehindManyItemsNotVisible() {
    ActivityEntity oldest = createSpacePost(SPACE, VIEWER, 1);
    ActivityEntity afterManyItems = createSpacePost(SPACE, VIEWER, 2);
    createHiddenPost(1700, 3);
    ActivityEntity afterSomeItems = createSpacePost(SPACE, VIEWER, 4);
    createHiddenPost(300, 5);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 6);
    savePosts();

    ActivityFilter filter = posterFilter(VIEWER);
    assertEquals(idsOf(newest), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 1));
    assertStatements(1);
    assertEquals(idsOf(afterSomeItems), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 1, 1));
    assertStatements(2);
    assertEquals(idsOf(afterManyItems), activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 2, 1));
    assertStatements(2);
    createHiddenPost(3000, 7);
    savePosts();
    assertEquals(idsOf(newest, afterSomeItems, afterManyItems, oldest),
                 activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 4));
    assertStatements(3);
  }

  public void testFiltersKeepingFewPostsAreReadAtOnce() {
    ActivityEntity post = createSpacePost(SPACE, VIEWER, 1);
    post.getCategories().add(new ActivityCategoryEntity(1L));
    pin(post, 1);
    savePosts();
    List<String> expected = idsOf(post);
    assertEquals(expected,
                 activityDAO.getActivityIdsByFilter(categories(posterFilter(VIEWER), List.of(1L), null), FOLLOWED, 0, 20));
    assertStatements(1);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(userFilter(new ActivityFilter()), MY_SPACES, 0, 20));
    assertStatements(1);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(pinned(new ActivityFilter()), MY_SPACES, 0, 20));
    assertStatements(1);
  }

  public void testVeryLargePageIsReadAtOnce() {
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 2);
    ActivityEntity oldest = createSpacePost(SPACE, VIEWER, 1);
    savePosts();
    List<String> expected = idsOf(newest, oldest);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, 0, 10001));
    assertStatements(1);
    assertEquals(List.of(), activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), FOLLOWED, Integer.MAX_VALUE, 20));
    assertStatements(1);
  }

  /**
   * Checks the home stream at once, then by pages of 20 posts
   */
  private void assertPagesOf(List<String> expected, ActivityFilter filter) {
    assertEquals(expected, activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 0));
    for (int offset = 0; offset < expected.size(); offset += 20) {
      assertEquals("offset " + offset,
                   expected.subList(offset, Math.min(offset + 20, expected.size())),
                   activityDAO.getActivityIdsByFilter(filter, FOLLOWED, offset, 20));
    }
  }

  /**
   * Compares each page with the same part of the whole stream, until the pages
   * after its end
   */
  private void assertPages(String name, ActivityFilter filter, List<String> ownerIds) {
    List<String> expected = getWholeStream(filter, ownerIds);
    if (ownerIds != null || filter.getSpaceIdentityId() > 0 || filter.getUserId() > 0 || filter.getPosterId() > 0) {
      assertFalse(name, expected.isEmpty());
    }
    assertEquals(name, expected, activityDAO.getActivityIdsByFilter(filter, ownerIds, 0, 0));
    assertEquals(name, expected.size(), activityDAO.getActivitiesCountByFilter(filter, ownerIds));
    for (int limit : new int[] { 3, 20 }) {
      for (int offset = 0; offset < expected.size() + 2 * limit; offset += limit) {
        List<String> page = expected.subList(Math.min(offset, expected.size()), Math.min(offset + limit, expected.size()));
        String message = name + ", offset " + offset + ", limit " + limit;
        assertEquals(message, page, activityDAO.getActivityIdsByFilter(filter, ownerIds, offset, limit));
        assertEquals(message,
                     page,
                     activityDAO.getActivityByFilter(filter, ownerIds, offset, limit).stream().map(String::valueOf).toList());
      }
    }
  }

  /**
   * The posts of a stream read by one query that starts from the posts
   */
  private List<String> getWholeStream(ActivityFilter filter, List<String> ownerIds) {
    String visibility;
    if (filter.getSpaceIdentityId() > 0) {
      visibility = filter.getUserId() > 0 ? "activity.posterId = :posterId AND activity.ownerId = :spaceId"
                                          : "activity.ownerId = :spaceId";
    } else if (filter.getUserId() > 0) {
      visibility = "activity.posterId = :posterId AND (activity.providerId = :userProviderId"
          + " OR (activity.providerId = :spaceProviderId AND activity.ownerId in (:ownerIds)))";
    } else if (filter.getPosterId() > 0) {
      visibility = "(activity.ownerId in (:ownerIds) OR (activity.posterId = :posterId AND activity.providerId = :userProviderId))";
    } else {
      visibility = "activity.ownerId in (:ownerIds)";
    }
    String text = "SELECT DISTINCT(activity.id), activity.pinDate, item.updatedDate updatedDate FROM SocActivity activity"
        + " INNER JOIN activity.streamItems item ON item.streamType in (:mainStreamTypes)"
        + (filter.getCategoryIds() == null ? "" : " INNER JOIN activity.categories catIn ON catIn.categoryId IN :categoryIds")
        + (filter.getExcludedCategoryIds() == null ? ""
                                                   : " LEFT JOIN activity.categories catOut ON catOut.categoryId IN :excludedCategoryIds")
        + " WHERE activity.hidden = false AND activity.parent IS NULL"
        + (filter.getExcludedCategoryIds() == null ? "" : " AND catOut.categoryId IS NULL")
        + " AND " + visibility
        + (filter.isPinned() ? " AND activity.pinned = true" : "")
        + " ORDER BY " + (filter.isShowPinned() ? "activity.pinDate DESC NULLS LAST, " : "")
        + "updatedDate DESC NULLS LAST, activity.id DESC";
    Map<String, Object> parameters = Map.of("mainStreamTypes",
                                            List.of(StreamType.SPACE, StreamType.POSTER),
                                            "ownerIds",
                                            ownerIds == null ? List.of() : ownerIds,
                                            "spaceId",
                                            String.valueOf(filter.getSpaceIdentityId()),
                                            "posterId",
                                            String.valueOf(VIEWER),
                                            "userProviderId",
                                            OrganizationIdentityProvider.NAME,
                                            "spaceProviderId",
                                            SpaceIdentityProvider.NAME,
                                            "categoryIds",
                                            filter.getCategoryIds() == null ? List.of() : filter.getCategoryIds(),
                                            "excludedCategoryIds",
                                            filter.getExcludedCategoryIds() == null ? List.of()
                                                                                    : filter.getExcludedCategoryIds());
    TypedQuery<Tuple> query = getEntityManager().createQuery(text, Tuple.class);
    query.getParameters().forEach(parameter -> query.setParameter(parameter.getName(), parameters.get(parameter.getName())));
    return new ArrayList<>(new LinkedHashSet<>(query.getResultList().stream().map(t -> String.valueOf(t.get(0))).toList()));
  }

  private EntityManager getEntityManager() {
    return getService(EntityManagerService.class).getEntityManager();
  }

  /**
   * Checks the number of queries run since the posts were saved or since the
   * last check
   */
  private void assertStatements(int expected) {
    assertEquals(expected, statistics.getQueryExecutionCount());
    statistics.clear();
  }

  private void createRandomPosts() {
    Random random = new Random(98313);
    long[] spaces = { SPACE, SPACE, SPACE2, OTHER_SPACE };
    long[] users = { VIEWER, CONNECTION, STRANGER };
    ActivityEntity post = null;
    for (int i = 0; i < 150; i++) {
      long poster = users[random.nextInt(users.length)];
      int date = random.nextInt(60);
      ActivityEntity parent = post;
      if (random.nextInt(4) == 0) {
        post = createUserPost(random.nextInt(3) == 0 ? users[random.nextInt(users.length)] : poster, poster, date);
      } else {
        post = createSpacePost(spaces[random.nextInt(spaces.length)], poster, date);
      }
      post.setHidden(random.nextInt(10) == 0);
      if (random.nextInt(5) == 0) {
        pin(post, random.nextInt(12));
      }
      for (long category = 1; category <= 3; category++) {
        if (random.nextInt(4) == 0) {
          post.getCategories().add(new ActivityCategoryEntity(category));
        }
      }
      if (parent != null && parent.getParent() == null && random.nextInt(10) == 0) {
        post.setParent(parent);
      }
      for (StreamType reaction : List.of(StreamType.LIKER, StreamType.COMMENTER, StreamType.MENTIONER)) {
        if (random.nextInt(4) == 0) {
          addItem(post, reaction, users[random.nextInt(users.length)], date + random.nextInt(60));
        }
      }
    }
    savePosts();
  }

  private ActivityEntity createSpacePost(long spaceId, long posterId, int date) {
    ActivityEntity post = createPost(SpaceIdentityProvider.NAME, spaceId, posterId);
    addItem(post, StreamType.SPACE, spaceId, date);
    addItem(post, StreamType.SPACE, posterId, date);
    return post;
  }

  private ActivityEntity createUserPost(long ownerId, long posterId, int date) {
    ActivityEntity post = createPost(OrganizationIdentityProvider.NAME, ownerId, posterId);
    addItem(post, StreamType.POSTER, posterId, date);
    if (ownerId != posterId) {
      addItem(post, StreamType.POSTER, ownerId, date);
    }
    return post;
  }

  private void createHiddenPost(int items, int date) {
    ActivityEntity post = createPost(SpaceIdentityProvider.NAME, SPACE, VIEWER);
    post.setHidden(true);
    IntStream.range(0, items).forEach(i -> addItem(post, StreamType.SPACE, SPACE, date));
  }

  private ActivityEntity createPost(String providerId, long ownerId, long posterId) {
    ActivityEntity post = new ActivityEntity();
    post.setTitle("post");
    post.setType("DEFAULT_ACTIVITY");
    post.setProviderId(providerId);
    post.setOwnerId(String.valueOf(ownerId));
    post.setPosterId(String.valueOf(posterId));
    post.setPosted(new Date(START));
    post.setUpdatedDate(new Date(START));
    post.setHidden(false);
    post.setLocked(false);
    newPosts.add(post);
    return post;
  }

  /**
   * Saves the new posts in the order of their creation, that their ids follow
   */
  private void savePosts() {
    newPosts.forEach(activityDAO::create);
    newPosts.clear();
    persist();
    statistics.clear();
  }

  private void addItem(ActivityEntity post, StreamType type, long ownerId, int date) {
    StreamItemEntity item = new StreamItemEntity(type);
    item.setOwnerId(ownerId);
    item.setUpdatedDate(new Date(START + date));
    post.addStreamItem(item);
  }

  private void pin(ActivityEntity post, int date) {
    post.setPinned(true);
    post.setPinDate(new Date(START + date * 1000));
  }

  private ActivityFilter posterFilter(long posterId) {
    ActivityFilter filter = new ActivityFilter();
    filter.setPosterId(posterId);
    return filter;
  }

  private ActivityFilter spaceFilter(long spaceId) {
    ActivityFilter filter = new ActivityFilter();
    filter.setSpaceIdentityId(spaceId);
    return filter;
  }

  private ActivityFilter userFilter(ActivityFilter filter) {
    filter.setUserId(VIEWER);
    return filter;
  }

  private ActivityFilter showPinned(ActivityFilter filter) {
    filter.setShowPinned(true);
    return filter;
  }

  private ActivityFilter pinned(ActivityFilter filter) {
    filter.setPinned(true);
    return showPinned(filter);
  }

  private ActivityFilter categories(ActivityFilter filter, List<Long> categoryIds, List<Long> excludedCategoryIds) {
    filter.setCategoryIds(categoryIds == null ? null : new ArrayList<>(categoryIds));
    filter.setExcludedCategoryIds(excludedCategoryIds);
    return filter;
  }

  private List<String> idsOf(ActivityEntity... posts) {
    return Arrays.stream(posts).map(post -> String.valueOf(post.getId())).toList();
  }

  private static List<String> ids(long... ids) {
    return Arrays.stream(ids).mapToObj(String::valueOf).toList();
  }

}
