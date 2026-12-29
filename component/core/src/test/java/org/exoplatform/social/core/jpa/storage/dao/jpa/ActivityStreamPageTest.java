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
package org.exoplatform.social.core.jpa.storage.dao.jpa;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.dao.ConnectionDAO;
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

  private static final long          TEN_MINUTES = 10 * 60 * 1000L;

  private static final List<String>  FOLLOWED    = ids(SPACE, SPACE2, VIEWER, CONNECTION);

  private static final List<String>  MY_SPACES   = ids(SPACE, SPACE2);

  private static final long          START       = 1700000000000L;

  private ActivityDAO                activityDAO;

  private long                       now         = START;

  private Statistics                 statistics;

  private final List<ActivityEntity> newPosts    = new ArrayList<>();

  @Override
  public void setUp() throws Exception {
    super.setUp();
    // Its own clock, and no stream known to be short
    activityDAO = new ActivityDAOImpl(getService(ConnectionDAO.class), () -> now);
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

  public void testPagesOfOneOwnerAndOfSeveral() {
    createRandomPosts();

    // The owners of the items count the viewer, not the owners of the posts
    for (List<String> streams : List.of(ids(VIEWER), ids(SPACE), ids(SPACE, SPACE), ids(VIEWER, SPACE), MY_SPACES)) {
      assertPages("home " + streams, posterFilter(VIEWER), streams);
      assertPages("home, pinned first " + streams, showPinned(posterFilter(VIEWER)), streams);
      assertPages("spaces " + streams, new ActivityFilter(), streams);
      assertPages("my posts " + streams, userFilter(new ActivityFilter()), streams);
    }
    assertPages("pinned posts of one space", pinned(new ActivityFilter()), ids(SPACE));
    assertPages("pinned posts of two spaces", pinned(new ActivityFilter()), MY_SPACES);
  }

  public void testScheduledPostsOfOneSpaceAndOfSeveral() {
    ActivityEntity mine = createSpacePost(SPACE, VIEWER, 3);
    ActivityEntity mineInSecondSpace = createSpacePost(SPACE2, VIEWER, 2);
    ActivityEntity ofConnection = createSpacePost(SPACE2, CONNECTION, 1);
    List.of(mine, mineInSecondSpace, ofConnection).forEach(post -> post.setPublicationStartTime(START));
    savePosts();

    ActivityFilter filter = userFilter(new ActivityFilter());
    filter.setScheduled(true);
    assertEquals(idsOf(mine), activityDAO.getActivityIdsByFilter(filter, ids(SPACE), 0, 20));
    assertEquals(idsOf(mineInSecondSpace, mine), activityDAO.getActivityIdsByFilter(filter, MY_SPACES, 0, 20));
    filter.setContentWriterSpaceIdentityIds(ids(SPACE2));
    assertEquals(idsOf(ofConnection, mineInSecondSpace, mine), activityDAO.getActivityIdsByFilter(filter, ids(SPACE), 0, 20));
    assertEquals(idsOf(ofConnection, mineInSecondSpace, mine), activityDAO.getActivityIdsByFilter(filter, MY_SPACES, 0, 20));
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
      forgetShortStreams();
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
    assertStatements(3);
    forgetShortStreams();
    assertEquals(idsOf(inSpace), activityDAO.getActivityIdsByFilter(new ActivityFilter(), ids(SPACE), 0, 1));
    assertStatements(1);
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
    forgetShortStreams();
    // More items than the ones first read: the pinned posts are read apart
    createHiddenPost(300, 1);
    savePosts();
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

  public void testStreamShorterThanItsPage() {
    ActivityEntity withoutItem = createPost(SpaceIdentityProvider.NAME, SPACE, STRANGER);
    addItem(withoutItem, StreamType.SPACE, STRANGER, 200);
    ActivityEntity oldest = createSpacePost(SPACE, VIEWER, 1);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 2);
    savePosts();

    List<String> expected = idsOf(newest, oldest, withoutItem);
    for (ActivityFilter filter : List.of(spaceFilter(SPACE), showPinned(spaceFilter(SPACE)))) {
      forgetShortStreams();
      assertEquals(expected, activityDAO.getActivityIdsByFilter(filter, null, 0, 20));
      assertStatements(2);
      forgetShortStreams();
      assertEquals(List.of(), activityDAO.getActivityIdsByFilter(filter, null, 20, 20));
      assertStatements(2);
    }
    forgetShortStreams();
    assertEquals(idsOf(newest, oldest), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 2));
    assertStatements(1);
    assertEquals(List.of(), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE2), null, 0, 20));
    assertStatements(2);
  }

  public void testShortStreamIsReadAtOnceTheNextTimes() {
    ActivityEntity oldest = createSpacePost(SPACE, VIEWER, 1);
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 2);
    pin(oldest, 1);
    savePosts();

    ActivityFilter filter = spaceFilter(SPACE);
    ActivityFilter pinnedFirst = showPinned(spaceFilter(SPACE));
    for (ActivityFilter first : List.of(filter, pinnedFirst)) {
      forgetShortStreams();
      activityDAO.getActivityIdsByFilter(first, null, 0, 20);
      assertStatements(2);
      // Whatever the page and the filter
      assertEquals(idsOf(newest, oldest), activityDAO.getActivityIdsByFilter(filter, null, 0, 20));
      assertStatements(1);
      assertEquals(idsOf(oldest, newest), activityDAO.getActivityIdsByFilter(pinnedFirst, null, 0, 20));
      assertStatements(1);
      assertEquals(idsOf(oldest), activityDAO.getActivityIdsByFilter(filter, null, 1, 1));
      assertStatements(1);
      assertEquals(List.of(), activityDAO.getActivityIdsByFilter(filter, null, 20, 20));
      assertStatements(1);
    }
    // Another stream
    activityDAO.getActivityIdsByFilter(posterFilter(VIEWER), ids(SPACE), 0, 20);
    assertStatements(2);
  }

  public void testShortStreamIsKnownWithTheClockOfTheServer() {
    ActivityEntity post = createSpacePost(SPACE, VIEWER, 1);
    savePosts();

    ActivityDAO serverActivityDAO = getService(ActivityDAO.class);
    for (int statements = 2; statements > 0; statements--) {
      assertEquals(idsOf(post), serverActivityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 20));
      assertStatements(statements);
    }
  }

  public void testStreamThatGrewIsReadByItsNewestItemsAfterTenMinutes() {
    ActivityEntity first = createSpacePost(SPACE, VIEWER, 1);
    savePosts();
    ActivityFilter filter = showPinned(spaceFilter(SPACE));
    assertEquals(idsOf(first), activityDAO.getActivityIdsByFilter(filter, null, 0, 1));
    assertStatements(2);

    createHiddenPost(300, 0);
    ActivityEntity last = createSpacePost(SPACE, VIEWER, 2);
    savePosts();
    now += TEN_MINUTES - 1;
    assertEquals(idsOf(last), activityDAO.getActivityIdsByFilter(filter, null, 0, 1));
    assertStatements(1);
    now++;
    // The newest items and the pinned posts, and the stream isn't short anymore
    for (int i = 0; i < 2; i++) {
      assertEquals(idsOf(last), activityDAO.getActivityIdsByFilter(filter, null, 0, 1));
      assertStatements(2);
    }
  }

  public void testStreamShortForSomePagesOnly() {
    ActivityEntity[] posts = IntStream.range(0, 10)
                                      .mapToObj(i -> createSpacePost(SPACE, VIEWER, 20 - i))
                                      .toArray(ActivityEntity[]::new);
    createHiddenPost(210, 0);
    savePosts();

    // 220 items, when a page reads 222 of them for 11 posts, and 220 for 10
    ActivityFilter filter = showPinned(spaceFilter(SPACE));
    assertEquals(idsOf(posts), activityDAO.getActivityIdsByFilter(filter, null, 0, 11));
    assertStatements(2);
    assertEquals(idsOf(posts), activityDAO.getActivityIdsByFilter(filter, null, 0, 11));
    assertStatements(1);
    // The newest items and the pinned posts
    assertEquals(idsOf(posts), activityDAO.getActivityIdsByFilter(filter, null, 0, 10));
    assertStatements(2);
    assertEquals(idsOf(posts), activityDAO.getActivityIdsByFilter(filter, null, 0, 11));
    assertStatements(1);
  }

  public void testStreamWithoutVisiblePostIsNotKnownToBeShort() {
    createHiddenPost(5, 0);
    savePosts();
    for (int i = 0; i < 2; i++) {
      assertEquals(List.of(), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 20));
      assertStatements(2);
    }
  }

  public void testStreamWhoseNewestItemsFillThePageIsNotKept() {
    ActivityEntity post = createSpacePost(SPACE, VIEWER, 1);
    savePosts();
    assertEquals(idsOf(post), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 1));
    assertStatements(1);
    assertEquals(idsOf(post), activityDAO.getActivityIdsByFilter(spaceFilter(SPACE), null, 0, 20));
    assertStatements(2);
  }

  public void testStreamOfManyOwnersIsNotKept() {
    ActivityEntity post = createSpacePost(SPACE, VIEWER, 1);
    savePosts();
    for (int owners = 10; owners <= 11; owners++) {
      List<String> streams = ids(LongStream.range(SPACE, SPACE + owners).toArray());
      assertEquals(idsOf(post), activityDAO.getActivityIdsByFilter(new ActivityFilter(), streams, 0, 20));
      assertStatements(2);
      assertEquals(idsOf(post), activityDAO.getActivityIdsByFilter(new ActivityFilter(), streams, 0, 20));
      assertStatements(owners == 10 ? 1 : 2);
    }
  }

  public void testHibernateKeepsTheQueriesOfOneSpace() {
    createSpacePost(SPACE, VIEWER, 2);
    createSpacePost(SPACE2, VIEWER, 1);
    createHiddenPost(300, 0);
    savePosts();

    // The page of a short stream, then the one of a stream with many items
    for (long space : new long[] { SPACE2, SPACE }) {
      for (ActivityFilter filter : List.of(spaceFilter(space), showPinned(spaceFilter(space)))) {
        forgetShortStreams();
        activityDAO.getActivityIdsByFilter(filter, null, 0, 20);
        activityDAO.getActivitiesCountByFilter(filter, null);
        forgetShortStreams();
        statistics.clear();
        activityDAO.getActivityIdsByFilter(filter, null, 0, 20);
        activityDAO.getActivitiesCountByFilter(filter, null);
        // A hit for the text of each query, and another one for its SQL
        assertEquals(2 * statistics.getQueryExecutionCount(), statistics.getQueryPlanCacheHitCount());
      }
    }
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
    List<ActivityEntity> posts = new ArrayList<>();
    IntStream.range(0, 8).forEach(i -> posts.add(createSpacePost(SPACE, VIEWER, 80 - i)));
    ActivityEntity withoutItem = createPost(SpaceIdentityProvider.NAME, SPACE, STRANGER);
    addItem(withoutItem, StreamType.SPACE, STRANGER, 200);
    posts.add(withoutItem);
    pin(posts.get(5), 1);
    pin(posts.get(7), 4);
    pin(posts.get(2), 2);
    pin(withoutItem, 3);
    savePosts();
    List<String> expected = Arrays.stream(new int[] { 7, 8, 2, 5, 0, 1, 3, 4, 6 })
                                  .mapToObj(i -> String.valueOf(posts.get(i).getId()))
                                  .toList();

    assertPagesAroundThePinnedPosts(expected);
    // More items than the ones first read
    createHiddenPost(300, 1);
    savePosts();
    assertPagesAroundThePinnedPosts(expected);
  }

  private void assertPagesAroundThePinnedPosts(List<String> expected) {
    for (int offset = 0; offset < expected.size(); offset++) {
      for (int limit = 1; limit <= expected.size() - offset; limit++) {
        forgetShortStreams();
        assertEquals("offset " + offset + ", limit " + limit,
                     expected.subList(offset, offset + limit),
                     activityDAO.getActivityIdsByFilter(showPinned(spaceFilter(SPACE)), null, offset, limit));
        assertStatements(2);
      }
    }
  }

  public void testPagesBehindManyItemsNotVisible() {
    ActivityEntity pinnedWithoutItem = createPost(SpaceIdentityProvider.NAME, SPACE, STRANGER);
    addItem(pinnedWithoutItem, StreamType.SPACE, STRANGER, 200);
    pin(pinnedWithoutItem, 1);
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
    // The pinned posts are read once
    assertEquals(idsOf(afterManyItems), activityDAO.getActivityIdsByFilter(showPinned(posterFilter(VIEWER)), FOLLOWED, 3, 1));
    assertStatements(3);
    // The query of all the posts isn't the one of the pinned posts, asked first
    assertEquals(idsOf(pinnedWithoutItem, newest, afterSomeItems, afterManyItems, oldest),
                 activityDAO.getActivityIdsByFilter(showPinned(posterFilter(VIEWER)), FOLLOWED, 0, 0));
    assertStatements(1);

    createHiddenPost(3000, 5);
    savePosts();
    List<String> expected = idsOf(newest, afterSomeItems, afterManyItems, oldest);
    assertEquals(expected, activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 4));
    assertStatements(3);
    // No post in the items first read
    createHiddenPost(300, 7);
    savePosts();
    assertEquals(expected, activityDAO.getActivityIdsByFilter(filter, FOLLOWED, 0, 4));
    assertStatements(2);
  }

  public void testPageNotFilledByTheSecondReadReadsAllThePostsEachTime() {
    ActivityEntity newest = createSpacePost(SPACE, VIEWER, 10);
    ActivityEntity[] older = IntStream.range(0, 4)
                                      .mapToObj(i -> createSpacePost(SPACE, VIEWER, 4 - i))
                                      .toArray(ActivityEntity[]::new);
    // More items than the newest ones first read, of a post of a space not asked
    ActivityEntity elsewhere = createPost(SpaceIdentityProvider.NAME, OTHER_SPACE, CONNECTION);
    IntStream.range(0, 1000).forEach(i -> addItem(elsewhere, StreamType.SPACE, CONNECTION, 5));
    savePosts();

    List<String> streams = ids(SPACE, CONNECTION);
    List<String> expected = idsOf(newest, older[0], older[1], older[2], older[3]);
    for (int i = 0; i < 2; i++) {
      // The newest items, ten times more of them, then all the posts
      assertEquals(expected, activityDAO.getActivityIdsByFilter(new ActivityFilter(), streams, 0, 20));
      assertStatements(3);
      // And the pinned posts
      assertEquals(expected, activityDAO.getActivityIdsByFilter(showPinned(new ActivityFilter()), streams, 0, 20));
      assertStatements(4);
    }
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
      forgetShortStreams();
      assertEquals("offset " + offset,
                   expected.subList(offset, Math.min(offset + 20, expected.size())),
                   activityDAO.getActivityIdsByFilter(filter, FOLLOWED, offset, 20));
    }
  }

  /**
   * Compares each page with the same part of the whole stream, until the pages
   * after its end: read from the newest items, then again when the stream may be
   * known to be short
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
        forgetShortStreams();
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

  private void forgetShortStreams() {
    now += TEN_MINUTES;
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
