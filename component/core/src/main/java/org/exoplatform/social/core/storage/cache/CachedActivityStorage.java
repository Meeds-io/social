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
package org.exoplatform.social.core.storage.cache;

import static org.exoplatform.social.core.storage.ActivityStorageException.Type.FAILED_TO_GET_ACTIVITY;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.cache.future.FutureExoCache;
import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.ActivityProcessor;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.activity.model.ActivityShareAction;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.SubCommentsPreview;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.RDBMSActivityStorageImpl;
import org.exoplatform.social.core.storage.ActivityStorageException;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.core.storage.cache.loader.ServiceContext;
import org.exoplatform.social.core.storage.cache.model.data.ActivityData;
import org.exoplatform.social.core.storage.cache.model.data.IntegerData;
import org.exoplatform.social.core.storage.cache.model.data.ListActivitiesData;
import org.exoplatform.social.core.storage.cache.model.key.ActivityListKey;
import org.exoplatform.social.core.storage.cache.model.key.ActivityKey;
import org.exoplatform.social.core.storage.cache.model.key.ListActivitiesKey;
import org.exoplatform.social.core.storage.cache.selector.ActivityAttachmentCacheSelector;
import org.exoplatform.social.core.storage.cache.selector.ActivityMetadataCacheSelector;
import org.exoplatform.social.core.storage.cache.selector.ActivityOwnerCacheSelector;
import org.exoplatform.social.core.storage.cache.selector.ActivityStreamOwnerCacheSelector;

import io.meeds.common.TransactionCallbacks;
import jakarta.persistence.EntityManager;

public class CachedActivityStorage implements ActivityStorage {

  /** Logger */
  private static final Log                                                                                LOG =
                                                                                                              ExoLogger.getLogger(CachedActivityStorage.class);

  private final ExoCache<ActivityKey, ActivityData>                                                       exoActivityCache;

  /*
   * Activity lists and counts are read from the storage on every call, never
   * through these two caches. ActivityListKey#equals joins "this field differs"
   * tests with &&, so two distinct keys of the same type are never equal and an
   * entry keyed by it is never read back. Correcting equals alone is not enough:
   * equals and hashCode cover different fields, the key holds a filter the
   * storage mutates, and no activity write invalidates these caches. The
   * platform neither fills nor clears them.
   */
  private final ExoCache<ActivityListKey, IntegerData>                                                   exoActivitiesCountCache;

  private final ExoCache<ListActivitiesKey, ListActivitiesData>                                           exoActivitiesCache;

  private final FutureExoCache<ActivityKey, ActivityData, ServiceContext<ActivityData>>                   activityCache;

  private ActivityStorage                                                                                 storage;

  /**
   * Empties the activity list and count caches on the whole cluster. The
   * platform does not call it, since no list or count is kept there.
   */
  public void clearCache() {

    try {
      exoActivitiesCache.clearCache();
      exoActivitiesCountCache.clearCache();
    } catch (Exception e) {
      LOG.error(e);
    }

  }

  public void clearOwnerCache(String ownerId) {

    try {
      exoActivityCache.select(new ActivityOwnerCacheSelector(ownerId));
    } catch (Exception e) {
      LOG.error(e);
    }

  }

  /**
   * Clears activities of input owner from cache.
   * 
   * @param streamOwner owner of stream to be cleared.
   */
  public void clearOwnerStreamCache(String streamOwner) {
    try {
      exoActivityCache.select(new ActivityStreamOwnerCacheSelector(streamOwner));
    } catch (Exception e) {
      LOG.error(e);
    }
  }

  /**
   * Clear activity cached.
   * 
   * @param activityId
   * @since 1.2.8
   */
  public void clearActivityCached(String activityId) {
    ActivityKey key = new ActivityKey(activityId);
    evictActivity(key);
  }

  /**
   * Build the activity list from the caches Ids.
   *
   * @param ids ids
   * @return activities
   */
  private List<ExoSocialActivity> buildActivities(List<String> ids) {

    List<ExoSocialActivity> activities = new ArrayList<ExoSocialActivity>();
    for (String id : ids) {
      ExoSocialActivity a = getActivity(id);
      activities.add(a);
    }
    return activities;

  }

  /**
   * Build the ids from the activity list.
   *
   * @param activities activities
   * @return ids
   */
  private List<String> buildIds(List<ExoSocialActivity> activities) {

    List<String> ids = new ArrayList<String>();
    for (ExoSocialActivity a : activities) {
      if (a == null) {
        continue;
      }
      ActivityKey k = new ActivityKey(a.getId());
      // Comments only: a post is kept by a load of it alone, as a write made
      // since the list read it is not in what the list holds
      if (a.isComment() && exoActivityCache.get(k) == null) {
        exoActivityCache.putLocal(k, new ActivityData(a));
      }
      ids.add(a.getId());
    }
    return ids;

  }

  public CachedActivityStorage(final RDBMSActivityStorageImpl storage, final SocialStorageCacheService cacheService) {

    //
    this.storage = storage;

    //
    this.exoActivityCache = cacheService.getActivityCache();
    this.exoActivitiesCountCache = cacheService.getActivitiesCountCache();
    this.exoActivitiesCache = cacheService.getActivitiesCache();

    this.activityCache = CacheType.ACTIVITY.createFutureCache(exoActivityCache);

  }

  /**
   * {@inheritDoc}
   */
  public ExoSocialActivity getActivity(final String activityId) throws ActivityStorageException {

    if (activityId == null || activityId.length() == 0) {
      return ActivityData.NULL.build();
    }
    //
    ActivityKey key = new ActivityKey(activityId);

    //
    ActivityData activity = activityCache.get(
                                              new ServiceContext<ActivityData>() {
                                                public ActivityData execute() {
                                                  try {
                                                    boolean inTransaction = isInTransaction();
                                                    ExoSocialActivity got = storage.getActivity(activityId);
                                                    if (got != null) {
                                                      if (inTransaction) {
                                                        got.setDirectCommentsCount(null);
                                                      }
                                                      return new ActivityData(got);
                                                    } else {
                                                      return ActivityData.NULL;
                                                    }
                                                  } catch (Exception e) {
                                                    throw new ActivityStorageException(FAILED_TO_GET_ACTIVITY,
                                                                                       "failed to get activity with id: "
                                                                                           + activityId,
                                                                                       e);
                                                  }
                                                }
                                              },
                                              key);

    //
    return activity.build();

  }

  @Override
  public boolean isActivityExists(String activityId) {
    ActivityKey key = new ActivityKey(activityId);
    ActivityData cachedActivityData = exoActivityCache.get(key);
    boolean cachedActivityExists = cachedActivityData != null && cachedActivityData.getId() != null;
    if (cachedActivityExists) {
      return true;
    } else {
      return storage.isActivityExists(activityId);
    }
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getUserActivities(final Identity owner) throws ActivityStorageException {
    return storage.getUserActivities(owner);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getUserActivities(final Identity owner, final long offset, final long limit)
                                                                                                              throws ActivityStorageException {
    return buildActivities(buildIds(storage.getUserActivities(owner, offset, limit)));
  }

  public List<String> getUserIdsActivities(final Identity owner,
                                           final long offset,
                                           final long limit) throws ActivityStorageException {
    return storage.getUserIdsActivities(owner, offset, limit);
  }

  /**
   * {@inheritDoc}
   */
  public void saveComment(final ExoSocialActivity activity, final ExoSocialActivity comment) throws ActivityStorageException {

    // An update can move a comment: what it was under before
    ExoSocialActivity previousComment = comment.getId() == null ? null : getActivity(comment.getId());

    //
    storage.saveComment(activity, comment);

    //
    evictComment(comment.getId());
    ExoSocialActivity savedComment = getActivity(comment.getId());
    exoActivityCache.put(new ActivityKey(comment.getId()), new ActivityData(savedComment));
    Set<ActivityKey> changed = new LinkedHashSet<>();
    changed.add(new ActivityKey(activity.getId()));
    // The post it is under may not be the given one, when it replies to a comment
    // of another post
    addPostKey(changed, previousComment);
    addPostKey(changed, savedComment);
    changed.forEach(this::evictActivity);
  }

  /**
   * {@inheritDoc}
   */
  public ExoSocialActivity saveActivity(final Identity owner, final ExoSocialActivity activity) throws ActivityStorageException {

    //
    ExoSocialActivity a = storage.saveActivity(owner, activity);

    //
    ActivityKey key = new ActivityKey(a.getId());
    evictActivity(key);

    //
    return getActivity(a.getId());

  }

  @Override
  public ExoSocialActivity hideActivity(String activityId) {
    ExoSocialActivity a = storage.hideActivity(activityId);
    ActivityKey key = new ActivityKey(a.getId());
    evictActivity(key);
    return a;
  }

  @Override
  public ExoSocialActivity publishScheduledActivity(String activityId) {
    ExoSocialActivity a = storage.publishScheduledActivity(activityId);
    if (a != null) {
      ActivityKey key = new ActivityKey(a.getId());
      evictActivity(key);
    }
    return a;
  }

  @Override
  public List<String> getScheduledActivityIds(long dueTime, int offset, int limit) {
    return storage.getScheduledActivityIds(dueTime, offset, limit);
  }

  @Override
  public ExoSocialActivity pinActivity(String activityId, String userIdentityId) {
    ExoSocialActivity a = storage.pinActivity(activityId, userIdentityId);
    ActivityKey key = new ActivityKey(a.getId());
    evictActivity(key);
    return a;
  }

  @Override
  public ExoSocialActivity unpinActivity(String activityId) {
    ExoSocialActivity a = storage.unpinActivity(activityId);
    ActivityKey key = new ActivityKey(a.getId());
    evictActivity(key);
    return a;
  }

  /**
   * {@inheritDoc}
   */
  public ExoSocialActivity getParentActivity(final ExoSocialActivity comment) throws ActivityStorageException {
    return getActivity(comment.getParentId());
  }

  /**
   * {@inheritDoc}
   */
  public void deleteActivity(final String activityId) throws ActivityStorageException {
    ExoSocialActivity activity = getActivity(activityId);
    if (activity != null && StringUtils.isNotBlank(activity.getParentId())) {
      deleteComment(activity.getParentId(), activityId);
    } else {
      storage.deleteActivity(activityId);
      ActivityKey key = new ActivityKey(activityId);
      evictActivity(key);
    }
  }

  /**
   * {@inheritDoc}
   */
  public void deleteComment(final String activityId, final String commentId) throws ActivityStorageException {

    // Read before the deletion: what it is under, not necessarily the given one,
    // and its replies, which are deleted with it
    ExoSocialActivity comment = getActivity(commentId);
    List<String> replyIds = comment == null ? Collections.emptyList() : storage.getSubCommentIds(comment);

    //
    storage.deleteComment(activityId, commentId);

    //
    Set<ActivityKey> changed = new LinkedHashSet<>();
    changed.add(new ActivityKey(activityId));
    addPostKey(changed, comment);
    changed.forEach(this::evictActivity);
    evictComment(commentId);
    replyIds.forEach(this::evictComment);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfUserActivities(final Identity owner) throws ActivityStorageException {
    return storage.getNumberOfUserActivities(owner);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int getActivitiesCountByFilter(Identity viewerIdentity, ActivityFilter activityFilter) {
    return storage.getActivitiesCountByFilter(viewerIdentity, activityFilter);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnUserActivities(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfNewerOnUserActivities(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getNewerOnUserActivities(final Identity ownerIdentity,
                                                          final ExoSocialActivity baseActivity,
                                                          final int limit) {
    return buildActivities(buildIds(storage.getNewerOnUserActivities(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfOlderOnUserActivities(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfOlderOnUserActivities(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getOlderOnUserActivities(final Identity ownerIdentity,
                                                          final ExoSocialActivity baseActivity,
                                                          final int limit) {
    return buildActivities(buildIds(storage.getOlderOnUserActivities(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getActivityFeed(final Identity ownerIdentity, final int offset, final int limit) {
    return buildActivities(buildIds(storage.getActivityFeed(ownerIdentity, offset, limit)));
  }

  @Override
  public List<String> getActivityIdsFeed(final Identity ownerIdentity, final int offset, final int limit) {
    return storage.getActivityIdsFeed(ownerIdentity, offset, limit);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfActivitesOnActivityFeed(final Identity ownerIdentity) {
    return storage.getNumberOfActivitesOnActivityFeed(ownerIdentity);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnActivityFeed(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfNewerOnActivityFeed(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getNewerOnActivityFeed(final Identity ownerIdentity,
                                                        final ExoSocialActivity baseActivity,
                                                        final int limit) {
    return buildActivities(buildIds(storage.getNewerOnActivityFeed(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfOlderOnActivityFeed(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfOlderOnActivityFeed(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getOlderOnActivityFeed(final Identity ownerIdentity,
                                                        final ExoSocialActivity baseActivity,
                                                        final int limit) {
    return buildActivities(buildIds(storage.getOlderOnActivityFeed(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getActivitiesOfConnections(final Identity ownerIdentity, final int offset, final int limit) {
    return buildActivities(buildIds(storage.getActivitiesOfConnections(ownerIdentity, offset, limit)));
  }

  @Override
  public List<String> getActivityIdsOfConnections(final Identity ownerIdentity, final int offset, final int limit) {
    return storage.getActivityIdsOfConnections(ownerIdentity, offset, limit);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfActivitiesOfConnections(final Identity ownerIdentity) {
    return storage.getNumberOfActivitiesOfConnections(ownerIdentity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getActivitiesOfIdentity(final Identity ownerIdentity, final long offset, final long limit)
                                                                                                                            throws ActivityStorageException {
    return storage.getActivitiesOfIdentity(ownerIdentity, offset, limit);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnActivitiesOfConnections(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfNewerOnActivitiesOfConnections(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getNewerOnActivitiesOfConnections(final Identity ownerIdentity,
                                                                   final ExoSocialActivity baseActivity,
                                                                   final long limit) {
    return buildActivities(buildIds(storage.getNewerOnActivitiesOfConnections(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfOlderOnActivitiesOfConnections(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfOlderOnActivitiesOfConnections(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getOlderOnActivitiesOfConnections(final Identity ownerIdentity,
                                                                   final ExoSocialActivity baseActivity,
                                                                   final int limit) {
    return buildActivities(buildIds(storage.getOlderOnActivitiesOfConnections(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getUserSpacesActivities(final Identity ownerIdentity, final int offset, final int limit) {
    return buildActivities(buildIds(storage.getUserSpacesActivities(ownerIdentity, offset, limit)));
  }

  @Override
  public List<String> getUserSpacesActivityIds(final Identity ownerIdentity, final int offset, final int limit) {
    return storage.getUserSpacesActivityIds(ownerIdentity, offset, limit);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfUserSpacesActivities(final Identity ownerIdentity) {
    return storage.getNumberOfUserSpacesActivities(ownerIdentity);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnUserSpacesActivities(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfNewerOnUserSpacesActivities(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getNewerOnUserSpacesActivities(final Identity ownerIdentity,
                                                                final ExoSocialActivity baseActivity,
                                                                final int limit) {
    return buildActivities(buildIds(storage.getNewerOnUserSpacesActivities(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfOlderOnUserSpacesActivities(final Identity ownerIdentity, final ExoSocialActivity baseActivity) {
    return storage.getNumberOfOlderOnUserSpacesActivities(ownerIdentity, baseActivity);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getOlderOnUserSpacesActivities(final Identity ownerIdentity,
                                                                final ExoSocialActivity baseActivity,
                                                                final int limit) {
    return buildActivities(buildIds(storage.getOlderOnUserSpacesActivities(ownerIdentity, baseActivity, limit)));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<ExoSocialActivity> getComments(final ExoSocialActivity existingActivity,
                                             final boolean loadSubComments,
                                             final int offset,
                                             final int limit) {
    return getComments(existingActivity, loadSubComments, offset, limit, false);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<ExoSocialActivity> getComments(final ExoSocialActivity existingActivity,
                                             final boolean loadSubComments,
                                             final int offset,
                                             final int limit,
                                             boolean sortDescending) {
    return getActivities(getCommentIds(existingActivity, loadSubComments, offset, limit, sortDescending));
  }

  @Override
  public List<String> getCommentIds(ExoSocialActivity existingActivity,
                                    boolean loadSubComments,
                                    int offset,
                                    int limit,
                                    boolean sortDescending) {
    // No list cache: the ids are read from the store, the comments from the
    // activity cache
    return storage.getCommentIds(existingActivity, loadSubComments, offset, limit, sortDescending);
  }

  @Override
  public List<String> getSubCommentIds(ExoSocialActivity comment) {
    return storage.getSubCommentIds(comment);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfComments(final ExoSocialActivity existingActivity) {
    ActivityData cachedActivity = getCachedActivityData(existingActivity.getId());
    Integer count = cachedActivity == null ? null : cachedActivity.getDirectCommentsCount();
    return count == null ? storage.getNumberOfComments(existingActivity) : count;
  }

  @Override
  public int getNumberOfAllComments(String activityId) {
    ActivityData cachedActivity = getCachedActivityData(activityId);
    Integer count = cachedActivity == null ? null : cachedActivity.getAllCommentsCount();
    return count == null ? storage.getNumberOfAllComments(activityId) : count;
  }

  /**
   * Looks the activity up in the cache without loading it: activity processors
   * count the comments of the activity being loaded, and the cache refuses to
   * load it again from there
   */
  private ActivityData getCachedActivityData(String activityId) {
    return StringUtils.isBlank(activityId) ? null : exoActivityCache.get(new ActivityKey(activityId));
  }

  /**
   * Adds the post a comment is under, whose numbers of comments a write on the
   * comment changes
   */
  private void addPostKey(Set<ActivityKey> keys, ExoSocialActivity comment) {
    if (comment != null && StringUtils.isNotBlank(comment.getParentId())) {
      keys.add(new ActivityKey(comment.getParentId()));
    }
  }

  /**
   * Evicts a comment under both forms of its identifier: it is cached under the
   * one it is asked with, with or without the comment prefix
   */
  private void evictComment(String commentId) {
    String number = StringUtils.removeStart(commentId, RDBMSActivityStorageImpl.COMMENT_PREFIX);
    evictActivity(new ActivityKey(number));
    evictActivity(new ActivityKey(RDBMSActivityStorageImpl.COMMENT_PREFIX + number));
  }

  /**
   * Evicts an entry now, and again once the caller's transaction completes: a
   * load made before its commit reads what was there before
   */
  private void evictActivity(ActivityKey key) {
    forgetAndRemove(key);
    TransactionCallbacks.afterCompletion(() -> forgetAndRemove(key));
  }

  /**
   * Forgets a load in progress before removing the entry: in the other order,
   * that load could still keep what it read before the write
   */
  private void forgetAndRemove(ActivityKey key) {
    activityCache.removeFuture(key);
    exoActivityCache.remove(key);
  }

  /**
   * @return true when a JPA transaction is active on the thread: what is read
   *         then may be what the database showed when that transaction started
   */
  private boolean isInTransaction() {
    EntityManagerService entityManagerService = ExoContainerContext.getService(EntityManagerService.class);
    EntityManager entityManager = entityManagerService == null ? null : entityManagerService.getEntityManager();
    return entityManager != null && entityManager.getTransaction().isActive();
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerComments(final ExoSocialActivity existingActivity, final ExoSocialActivity baseComment) {
    return storage.getNumberOfNewerComments(existingActivity, baseComment);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getNewerComments(final ExoSocialActivity existingActivity,
                                                  final ExoSocialActivity baseComment,
                                                  final int limit) {
    return storage.getNewerComments(existingActivity, baseComment, limit);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfOlderComments(final ExoSocialActivity existingActivity, final ExoSocialActivity baseComment) {
    return storage.getNumberOfOlderComments(existingActivity, baseComment);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getOlderComments(final ExoSocialActivity existingActivity,
                                                  final ExoSocialActivity baseComment,
                                                  final int limit) {
    return storage.getOlderComments(existingActivity, baseComment, limit);
  }

  /**
   * {@inheritDoc}
   */
  public SortedSet<ActivityProcessor> getActivityProcessors() {
    return storage.getActivityProcessors();
  }

  /**
   * {@inheritDoc}
   */
  public void updateActivity(final ExoSocialActivity existingActivity) throws ActivityStorageException {

    //
    storage.updateActivity(existingActivity);

    //
    if (StringUtils.startsWith(existingActivity.getId(), RDBMSActivityStorageImpl.COMMENT_PREFIX)) {
      evictComment(existingActivity.getId());
    } else {
      evictActivity(new ActivityKey(existingActivity.getId()));
    }
    if (existingActivity.getParentId() != null) {
      evictActivity(new ActivityKey(existingActivity.getParentId()));
    }
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnActivityFeed(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfNewerOnActivityFeed(ownerIdentity, sinceTime);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnUserActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfNewerOnUserActivities(ownerIdentity, sinceTime);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnActivitiesOfConnections(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfNewerOnActivitiesOfConnections(ownerIdentity, sinceTime);
  }

  /**
   * {@inheritDoc}
   */
  public int getNumberOfNewerOnUserSpacesActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfNewerOnUserSpacesActivities(ownerIdentity, sinceTime);
  }

  @Override
  public int getNumberOfSpaceActivities(final Identity spaceIdentity) {
    return storage.getNumberOfSpaceActivities(spaceIdentity);
  }

  @Override
  public int getNumberOfSpaceActivitiesForUpgrade(final Identity spaceIdentity) {
    return storage.getNumberOfSpaceActivitiesForUpgrade(spaceIdentity);
  }

  @Override
  public List<ExoSocialActivity> getSpaceActivities(final Identity ownerIdentity, final int offset, final int limit) {
    return buildActivities(buildIds(storage.getSpaceActivities(ownerIdentity, offset, limit)));
  }

  @Override
  public List<String> getSpaceActivityIds(final Identity spaceIdentity, final int offset, final int limit) {
    return storage.getSpaceActivityIds(spaceIdentity, offset, limit);
  }

  @Override
  public List<ExoSocialActivity> getSpaceActivitiesForUpgrade(final Identity ownerIdentity, final int offset, final int limit) {
    return buildActivities(buildIds(storage.getSpaceActivitiesForUpgrade(ownerIdentity, offset, limit)));
  }

  @Override
  public List<ExoSocialActivity> getActivitiesByPoster(final Identity posterIdentity,
                                                       final int offset,
                                                       final int limit) {
    return buildActivities(buildIds(storage.getActivitiesByPoster(posterIdentity, offset, limit)));
  }

  @Override
  public List<ExoSocialActivity> getActivitiesByPoster(final Identity posterIdentity,
                                                       final int offset,
                                                       final int limit,
                                                       final String... activityTypes) {
    return buildActivities(buildIds(storage.getActivitiesByPoster(posterIdentity, offset, limit, activityTypes)));
  }

  @Override
  public int getNumberOfActivitiesByPoster(final Identity posterIdentity) {
    return storage.getNumberOfActivitiesByPoster(posterIdentity);
  }

  @Override
  public int getNumberOfActivitiesByPoster(final Identity ownerIdentity, final Identity viewerIdentity) {
    return storage.getNumberOfActivitiesByPoster(ownerIdentity, viewerIdentity);
  }

  @Override
  public List<ExoSocialActivity> getNewerOnSpaceActivities(final Identity ownerIdentity,
                                                           final ExoSocialActivity baseActivity,
                                                           final int limit) {
    return buildActivities(buildIds(storage.getNewerOnSpaceActivities(ownerIdentity, baseActivity, limit)));
  }

  @Override
  public int getNumberOfNewerOnSpaceActivities(final Identity ownerIdentity,
                                               final ExoSocialActivity baseActivity) {
    return storage.getNumberOfNewerOnSpaceActivities(ownerIdentity, baseActivity);
  }

  @Override
  public List<ExoSocialActivity> getOlderOnSpaceActivities(final Identity ownerIdentity,
                                                           final ExoSocialActivity baseActivity,
                                                           final int limit) {
    return buildActivities(buildIds(storage.getOlderOnSpaceActivities(ownerIdentity, baseActivity, limit)));
  }

  @Override
  public int getNumberOfOlderOnSpaceActivities(final Identity ownerIdentity,
                                               final ExoSocialActivity baseActivity) {
    return storage.getNumberOfOlderOnSpaceActivities(ownerIdentity, baseActivity);
  }

  @Override
  public int getNumberOfNewerOnSpaceActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfNewerOnUserSpacesActivities(ownerIdentity, sinceTime);
  }

  public List<ExoSocialActivity> getNewerFeedActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getNewerFeedActivities(owner, sinceTime, limit)));
  }

  public List<ExoSocialActivity> getNewerSpaceActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getNewerSpaceActivities(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getNewerUserActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getNewerUserActivities(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getNewerUserSpacesActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getNewerUserSpacesActivities(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getNewerActivitiesOfConnections(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getNewerActivitiesOfConnections(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getActivities(final Identity owner,
                                               final Identity viewer,
                                               final long offset,
                                               final long limit) throws ActivityStorageException {
    return buildActivities(buildIds(storage.getActivities(owner, viewer, offset, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderFeedActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getOlderFeedActivities(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderUserActivities(final Identity ownerIdentity, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getOlderUserActivities(ownerIdentity, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderUserSpacesActivities(final Identity ownerIdentity,
                                                              final Long sinceTime,
                                                              final int limit) {
    return buildActivities(buildIds(storage.getOlderUserSpacesActivities(ownerIdentity, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderActivitiesOfConnections(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getOlderActivitiesOfConnections(owner, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderSpaceActivities(final Identity owner, final Long sinceTime, final int limit) {
    return buildActivities(buildIds(storage.getOlderSpaceActivities(owner, sinceTime, limit)));
  }

  @Override
  public int getNumberOfOlderOnActivityFeed(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfOlderOnActivityFeed(ownerIdentity, sinceTime);
  }

  @Override
  public int getNumberOfOlderOnUserActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfOlderOnUserActivities(ownerIdentity, sinceTime);
  }

  @Override
  public int getNumberOfOlderOnActivitiesOfConnections(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfOlderOnActivitiesOfConnections(ownerIdentity, sinceTime);
  }

  @Override
  public int getNumberOfOlderOnUserSpacesActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfOlderOnUserSpacesActivities(ownerIdentity, sinceTime);
  }

  @Override
  public int getNumberOfOlderOnSpaceActivities(final Identity ownerIdentity, final Long sinceTime) {
    return storage.getNumberOfOlderOnSpaceActivities(ownerIdentity, sinceTime);
  }

  @Override
  public List<ExoSocialActivity> getNewerComments(final ExoSocialActivity existingActivity,
                                                  final Long sinceTime,
                                                  final int limit) {
    return buildActivities(buildIds(storage.getNewerComments(existingActivity, sinceTime, limit)));
  }

  @Override
  public List<ExoSocialActivity> getOlderComments(final ExoSocialActivity existingActivity,
                                                  final Long sinceTime,
                                                  final int limit) {
    return buildActivities(buildIds(storage.getOlderComments(existingActivity, sinceTime, limit)));
  }

  @Override
  public int getNumberOfNewerComments(final ExoSocialActivity existingActivity, final Long sinceTime) {
    return storage.getNumberOfNewerComments(existingActivity, sinceTime);
  }

  @Override
  public int getNumberOfOlderComments(final ExoSocialActivity existingActivity, final Long sinceTime) {
    return storage.getNumberOfOlderComments(existingActivity, sinceTime);
  }

  @Override
  public List<ExoSocialActivity> getUserActivitiesForUpgrade(final Identity owner,
                                                             final long offset,
                                                             final long limit) throws ActivityStorageException {
    return buildActivities(buildIds(storage.getUserActivitiesForUpgrade(owner, offset, limit)));
  }

  @Override
  public List<ExoSocialActivity> getActivitiesByFilter(Identity viewerIdentity,
                                                       ActivityFilter activityFilter,
                                                       long offset,
                                                       long limit) {
    return buildActivities(storage.getActivityIdsByFilter(viewerIdentity, activityFilter, offset, limit));
  }

  @Override
  public List<String> getActivityIdsByFilter(Identity viewerIdentity, ActivityFilter activityFilter, long offset, long limit) {
    return storage.getActivityIdsByFilter(viewerIdentity, activityFilter, offset, limit);
  }

  @Override
  public int getNumberOfUserActivitiesForUpgrade(final Identity owner) throws ActivityStorageException {
    return storage.getNumberOfUserActivitiesForUpgrade(owner);
  }

  @Override
  public List<ExoSocialActivity> getActivityFeedForUpgrade(final Identity ownerIdentity,
                                                           final int offset,
                                                           final int limit) {
    return buildActivities(buildIds(storage.getActivityFeedForUpgrade(ownerIdentity, offset, limit)));
  }

  @Override
  public int getNumberOfActivitesOnActivityFeedForUpgrade(final Identity ownerIdentity) {
    return storage.getNumberOfActivitesOnActivityFeedForUpgrade(ownerIdentity);
  }

  @Override
  public List<ExoSocialActivity> getActivitiesOfConnectionsForUpgrade(final Identity ownerIdentity,
                                                                      final int offset,
                                                                      final int limit) {
    return buildActivities(buildIds(storage.getActivitiesOfConnectionsForUpgrade(ownerIdentity, offset, limit)));
  }

  @Override
  public int getNumberOfActivitiesOfConnectionsForUpgrade(final Identity ownerIdentity) {
    return storage.getNumberOfActivitiesOfConnectionsForUpgrade(ownerIdentity);
  }

  @Override
  public List<ExoSocialActivity> getUserSpacesActivitiesForUpgrade(final Identity ownerIdentity,
                                                                   final int offset,
                                                                   final int limit) {
    return buildActivities(buildIds(storage.getUserSpacesActivitiesForUpgrade(ownerIdentity, offset, limit)));
  }

  @Override
  public int getNumberOfUserSpacesActivitiesForUpgrade(final Identity ownerIdentity) {
    return storage.getNumberOfUserSpacesActivitiesForUpgrade(ownerIdentity);
  }

  @Override
  public List<ExoSocialActivity> getAllActivities(int index, int limit) {
    return storage.getAllActivities(index, limit);
  }

  /**
   * {@inheritDoc}
   */
  public List<ExoSocialActivity> getSubComments(ExoSocialActivity comment) {
    return getActivities(getSubCommentIds(comment));
  }

  @Override
  public Map<String, SubCommentsPreview> getSubCommentsPreviews(List<String> commentIds, int limit) {
    // No list cache: the store reads the reply keys, then the replies together,
    // from the activity cache those it holds
    return storage.getSubCommentsPreviews(commentIds, limit);
  }

  @Override
  public List<ExoSocialActivity> getActivities(List<String> activityIdList) {
    if (activityIdList == null || activityIdList.isEmpty()) {
      return Collections.emptyList();
    }
    List<String> activityIdsToGetFromStore = new ArrayList<>();
    Map<String, ExoSocialActivity> resultMap = new HashMap<>();
    for (String activityId : activityIdList) {
      ActivityData activityData = exoActivityCache.get(new ActivityKey(activityId));
      if (activityData == null) {
        // Retrieve activity from store
        activityIdsToGetFromStore.add(activityId);
      } else if (activityData != ActivityData.NULL && activityData.getId() != null) {
        // Add found activity in cache into results
        resultMap.put(activityId, activityData.build());
      } else {
        // activity is equals to ActivityData.NULL,
        // thus no need to add it in results, not get it from store
      }
    }
    List<ExoSocialActivity> activitiesGotFromStore = storage.getActivities(activityIdsToGetFromStore);
    if (activitiesGotFromStore != null && !activitiesGotFromStore.isEmpty()) {
      for (ExoSocialActivity exoSocialActivity : activitiesGotFromStore) {
        ActivityKey key = new ActivityKey(exoSocialActivity.getId());
        // Update local cache by found value, unless cached since the storage read,
        // without its number of comments: unlike a load of one post, this read is
        // not forgotten when a comment is written meanwhile
        ActivityData activityData = exoActivityCache.get(key);
        if (activityData == null) {
          exoSocialActivity.setDirectCommentsCount(null);
          activityData = new ActivityData(exoSocialActivity);
          activityCache.putOnly(key, activityData);
        }
        // A copy, as the caller changes what it reads (translated template params)
        ExoSocialActivity copy = activityData.build();
        resultMap.put(exoSocialActivity.getId(), copy);
        // A comment may be asked by its number, without the comment prefix
        resultMap.put(StringUtils.removeStart(exoSocialActivity.getId(), RDBMSActivityStorageImpl.COMMENT_PREFIX), copy);
      }
    }
    List<ExoSocialActivity> result = new ArrayList<>();
    // Compute result list switch requested order from original IDs List
    for (String activityId : activityIdList) {
      ExoSocialActivity exoSocialActivity = resultMap.get(activityId);
      if (exoSocialActivity == null) {
        continue;
      }
      result.add(exoSocialActivity);
    }
    return result;
  }

  @Override
  public Set<Long> getStreamFeedOwnerIds(Identity identity) {
    return storage.getStreamFeedOwnerIds(identity);
  }

  @Override
  public ActivityShareAction createShareActivityAction(ActivityShareAction activityShareAction) {
    activityShareAction = storage.createShareActivityAction(activityShareAction);

    ActivityKey key = new ActivityKey(String.valueOf(activityShareAction.getActivityId()));
    evictActivity(key);

    return activityShareAction;
  }

  @Override
  public List<Long> getActivityCategoryIds(long spaceIdentityId) {
    return storage.getActivityCategoryIds(spaceIdentityId);
  }

  @Override
  public List<Long> getActivityCategoryIds(Set<Long> streamFeedOwnerIds) {
    return storage.getActivityCategoryIds(streamFeedOwnerIds);
  }

  public void clearActivityCachedByAttachmentId(String attachmentId) {
    try {
      exoActivityCache.select(new ActivityAttachmentCacheSelector(attachmentId));
    } catch (Exception e) {
      LOG.error("Error clearing cache of activities having attachment with id {}", attachmentId, e);
    }
  }

  public boolean clearActivityByMetadataObject(String objectType, String objectId) {
    ActivityMetadataCacheSelector metadataCacheSelector = new ActivityMetadataCacheSelector(objectType, objectId);
    try {
      exoActivityCache.select(metadataCacheSelector);
    } catch (Exception e) {
      LOG.error("Error clearing cache of activities having using metadata object {}/{}", objectType, objectId, e);
    }
    return metadataCacheSelector.isFound();
  }

}
