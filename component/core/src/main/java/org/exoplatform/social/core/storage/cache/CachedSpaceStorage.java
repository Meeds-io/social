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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.ArrayUtils;

import org.exoplatform.commons.cache.future.FutureExoCache;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.jpa.storage.dao.SpaceExternalInvitationDAO;
import org.exoplatform.social.core.jpa.storage.dao.SpaceMemberDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.SpaceDAO;
import org.exoplatform.social.core.search.Sorting;
import org.exoplatform.social.core.space.SpaceFilter;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.storage.SpaceStorageException;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.core.storage.cache.loader.ServiceContext;
import org.exoplatform.social.core.storage.cache.model.data.IntegerData;
import org.exoplatform.social.core.storage.cache.model.data.ListIdentitiesData;
import org.exoplatform.social.core.storage.cache.model.data.ListSpacesData;
import org.exoplatform.social.core.storage.cache.model.data.SpaceData;
import org.exoplatform.social.core.storage.cache.model.key.ListIdentitiesKey;
import org.exoplatform.social.core.storage.cache.model.key.ListSpacesKey;
import org.exoplatform.social.core.storage.cache.model.key.SpaceFilterKey;
import org.exoplatform.social.core.storage.cache.model.key.SpaceKey;
import org.exoplatform.social.core.storage.cache.model.key.SpaceRefKey;
import org.exoplatform.social.core.storage.cache.model.key.SpaceType;
import org.exoplatform.social.core.storage.cache.selector.IdentityCacheSelector;
import org.exoplatform.social.core.storage.cache.selector.LastAccessedSpacesCacheSelector;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.web.security.security.RemindPasswordTokenService;

import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.constant.UserSpacesScope;
import io.meeds.social.space.model.MembershipChange;
import io.meeds.social.space.model.MembershipChangeResult;

public class CachedSpaceStorage extends SpaceStorage {

  private static final SpaceKey                                                                    EMPTY_SPACE_KEY =
                                                                                                                   new SpaceKey(0);

  /** Logger */
  private static final Log                                                                         LOG             =
                                                                                                       ExoLogger.getLogger(CachedSpaceStorage.class);

  private final ExoCache<SpaceKey, SpaceData>                                                      spaceCache;

  private final ExoCache<SpaceRefKey, SpaceKey>                                                    spaceRefCache;

  private final ExoCache<SpaceFilterKey, IntegerData>                                              spacesCountCache;

  private final ExoCache<SpaceKey, HashMap<Long, Long>>                                            spacesCountByTemplateCache;

  private final ExoCache<ListSpacesKey, ListSpacesData>                                            spacesCache;

  private final ExoCache<ListIdentitiesKey, ListIdentitiesData>                                    identitiesCache;

  private final FutureExoCache<SpaceKey, SpaceData, ServiceContext<SpaceData>>                     spaceFutureCache;

  private final FutureExoCache<SpaceRefKey, SpaceKey, ServiceContext<SpaceKey>>                    spaceRefFutureCache;

  private final FutureExoCache<SpaceFilterKey, IntegerData, ServiceContext<IntegerData>>           spacesCountFutureCache;

  private final FutureExoCache<SpaceKey, HashMap<Long, Long>, ServiceContext<HashMap<Long, Long>>> spacesCountByTemplateFutureCache;

  private final FutureExoCache<ListSpacesKey, ListSpacesData, ServiceContext<ListSpacesData>>      spacesFutureCache;

  private SocialStorageCacheService                                                                cacheService;

  private CachedActivityStorage                                                                    cachedActivityStorage;

  private CachedIdentityStorage                                                                    cachedIdentityStorage;

  public CachedSpaceStorage(SpaceDAO spaceDAO, // NOSONAR
                            SpaceMemberDAO spaceMemberDAO,
                            IdentityStorage identityStorage,
                            IdentityDAO identityDAO,
                            ActivityDAO activityDAO,
                            SpaceExternalInvitationDAO spaceExternalInvitationDAO,
                            SocialStorageCacheService cacheService,
                            FavoriteService favoriteService,
                            RemindPasswordTokenService remindPasswordTokenService) {
    super(spaceDAO,
          spaceMemberDAO,
          identityStorage,
          identityDAO,
          activityDAO,
          spaceExternalInvitationDAO,
          favoriteService,
          remindPasswordTokenService);
    this.cacheService = cacheService;

    this.spaceCache = cacheService.getSpaceCache();
    this.spaceRefCache = cacheService.getSpaceRefCache();
    this.spacesCountCache = cacheService.getSpacesCountCache();
    this.spacesCache = cacheService.getSpacesCache();
    this.identitiesCache = cacheService.getIdentitiesCache();
    this.spacesCountByTemplateCache = cacheService.getSpacesCountByTemplateCache();

    this.spaceFutureCache = CacheType.SPACE.createFutureCache(spaceCache);
    this.spaceRefFutureCache = CacheType.SPACE_REF.createFutureCache(spaceRefCache);
    this.spacesCountFutureCache = CacheType.SPACES_COUNT.createFutureCache(spacesCountCache);
    this.spacesCountByTemplateFutureCache = CacheType.SPACES_COUNT_BY_TEMPLATE.createFutureCache(spacesCountByTemplateCache);
    this.spacesFutureCache = CacheType.SPACES.createFutureCache(spacesCache);

  }

  /**
   * Build the activity list from the caches Ids.
   *
   * @param data ids
   * @return activities
   */
  private List<Space> buildSpaces(ListSpacesData data) {

    List<Space> spaces = new ArrayList<>();
    for (SpaceKey k : data.getIds()) {
      Space s = getSpaceById(k.getId());
      spaces.add(s);
    }
    return spaces;

  }

  private List<String> buildIds(ListSpacesData data) {
    if (data == null || data.getIds() == null) {
      return Collections.emptyList();
    } else {
      List<String> identityIds = new ArrayList<>();
      for (SpaceKey k : data.getIds()) {
        identityIds.add(String.valueOf(k.getId()));
      }
      return identityIds;
    }
  }

  /**
   * Get cached identity storage.
   * 
   * @return
   * @since 1.2.8
   */
  public CachedIdentityStorage getCachedIdentityStorage() {
    if (cachedIdentityStorage == null) {
      cachedIdentityStorage = PortalContainer.getInstance()
                                             .getComponentInstanceOfType(CachedIdentityStorage.class);
    }
    return cachedIdentityStorage;
  }

  /**
   * Build the ids from the space list.
   *
   * @param spaces spaces
   * @return ids
   */
  private ListSpacesData buildIds(List<Space> spaces) {
    List<SpaceKey> data = new ArrayList<>();
    for (Space s : spaces) {
      SpaceKey k = putSpaceInCacheIfNotExists(s);
      data.add(k);
    }
    return new ListSpacesData(data);
  }

  /**
   * Build the ids from the space identity id list.
   *
   * @param spaceIds identities
   * @return identities
   */
  private ListSpacesData buildListIdentityIds(List<String> spaceIds) {
    List<SpaceKey> data = new ArrayList<>();
    for (String spaceId : spaceIds) {
      SpaceKey k = new SpaceKey(Long.parseLong(spaceId));
      data.add(k);
    }
    return new ListSpacesData(data);
  }

  @Override
  public Space saveSpace(final Space space, final boolean isNew) {
    try {
      return super.saveSpace(space, isNew);
    } finally {
      spaceCache.remove(new SpaceKey(space.getSpaceId()));
      clearSpaceCache();
      clearIdentityCache();
      cleanRef(space);
    }
  }

  @Override
  public Space saveSpace(final Space space, Long parentSpaceId, final boolean isNew) {
    try {
      return super.saveSpace(space, parentSpaceId, isNew);
    } finally {
      spaceCache.remove(new SpaceKey(space.getSpaceId()));
      clearSpaceCache();
      clearIdentityCache();
      cleanRef(space);
    }
  }

  @Override
  public MembershipChangeResult changeMembership(long spaceId,
                                                 String userId,
                                                 MembershipChange change) throws ObjectNotFoundException {
    SpaceKey key = new SpaceKey(spaceId);
    boolean evict = true;
    try {
      MembershipChangeResult result = super.changeMembership(spaceId, userId, change);
      // after a change that writes nothing, only a cached space that differs
      // from the user's statuses is evicted
      evict = !result.isEmpty() || !isCachedAs(key, userId, result.held());
      return result;
    } finally {
      if (evict) {
        spaceCache.remove(key);
        clearSpaceCache();
        clearIdentityCache();
      }
    }
  }

  @Override
  public void renameSpace(Space space) throws SpaceStorageException {
    Space existingSpace = getSpaceById(space.getSpaceId());
    String oldPrettyName = existingSpace.getPrettyName();

    //
    super.renameSpace(space);

    // remove identity and profile from cache
    cachedIdentityStorage = this.getCachedIdentityStorage();
    Identity identitySpace = cachedIdentityStorage.findIdentity(SpaceIdentityProvider.NAME,
                                                                space.getPrettyName());
    if (identitySpace == null) {
      identitySpace = cachedIdentityStorage.findIdentity(SpaceIdentityProvider.NAME, oldPrettyName);
    }

    if (identitySpace != null) {
      cachedIdentityStorage.clearIdentityCached(identitySpace, oldPrettyName);
    }

    // remove activities cached of a space
    cachedActivityStorage = this.getCachedActivityStorage();
    cachedActivityStorage.clearOwnerStreamCache(oldPrettyName);

    // remove space cached
    spaceCache.remove(new SpaceKey(space.getSpaceId()));
    clearSpaceCache();
    clearIdentityCache();
    cleanRef(space);
    spaceRefCache.remove(new SpaceRefKey(oldPrettyName));
    spaceRefCache.remove(new SpaceRefKey(null, space.getGroupId()));
  }

  @Override
  public void deleteSpace(final String id) throws SpaceStorageException {

    //
    Space space = getSpaceById(Long.parseLong(id));
    super.deleteSpace(id);

    //
    spaceCache.remove(new SpaceKey(Long.parseLong(id)));
    clearSpaceCache();
    cleanRef(space);

  }

  @Override
  public void ignoreSpace(String spaceId, String userId) {
    try {
      super.ignoreSpace(spaceId, userId);
    } finally {
      spaceCache.remove(new SpaceKey(Long.parseLong(spaceId)));
      clearSpaceCache();
      clearIdentityCache();
    }
  }

  @Override
  public List<Space> getManagerSpacesByFilter(
                                              final String userId,
                                              final SpaceFilter spaceFilter,
                                              final long offset,
                                              final long limit) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.MANAGER);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got = CachedSpaceStorage.super.getManagerSpacesByFilter(userId,
                                                                          spaceFilter,
                                                                          offset,
                                                                          limit);
      return buildIds(got);
    },
                                                listKey);
    return buildSpaces(keys);

  }

  @Override
  public int getManagerSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.MANAGER);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getManagerSpacesByFilterCount(userId,
                                                                                                                   spaceFilter)),
                                      key)
                                 .build();
  }

  @Override
  public int getMemberSpacesByFilterCount(final String userId, final SpaceFilter spaceFilter) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.MEMBER);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getMemberSpacesByFilterCount(userId,
                                                                                                                  spaceFilter)),
                                      key)
                                 .build();

  }

  @Override
  public List<Space> getMemberSpacesByFilter(
                                             final String userId,
                                             final SpaceFilter spaceFilter,
                                             final long offset,
                                             final long limit) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.MEMBER);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got =
                      CachedSpaceStorage.super.getMemberSpacesByFilter(userId,
                                                                       spaceFilter,
                                                                       offset,
                                                                       limit);
      return buildIds(got);
    }, listKey);
    return buildSpaces(keys);
  }

  /**
   * {@inheritDoc}
   * <p>
   * Only the first page is cached. This listing is the first family of
   * {@code spacesCache} keyed on a <b>pair</b> of users (owner x viewer x
   * scope), where every other family is keyed on a single one, and the cache is
   * shared: the region is registered outside this repository, in
   * {@code Meeds-io/meeds} ->
   * {@code webapps/plf-meeds-extension/src/main/webapp/WEB-INF/conf/meeds/cache-configuration.xml},
   * as {@code ${meeds.cache.social.SpacesCache.MaxNodes:4000}} entries for every
   * space listing of the instance, with no implementation or strategy set, so
   * eviction is FIFO: the oldest entry goes first, however hot it is. Caching
   * the drawer's subsequent pages as well would let profile browsing evict the
   * listings this cache exists for — the home spaces widget, the space
   * directory. Bounding the new family to the page that renders on every
   * profile view is the fallback the specification states for this cardinality
   * (eXIP 7.3.0.18, note 50524 §4).
   * <p>
   * The bypass removes the offset dimension, not the {@code limit} one:
   * {@link ListSpacesKey} compares both, so a caller varying {@code limit} still
   * multiplies entries. The widget and the drawer each pass a fixed page size,
   * and the REST endpoint bounds {@code limit} to
   * {@code UserSpacesRest.MAX_LIMIT}.
   */
  @Override
  public List<Space> getUserSpaces(String viewerUsername,
                                   String profileOwnerUsername,
                                   UserSpacesScope scope,
                                   Sorting sorting,
                                   long offset,
                                   long limit) {
    validateUserSpacesArguments(viewerUsername, profileOwnerUsername);
    if (offset > 0) {
      return super.getUserSpaces(viewerUsername, profileOwnerUsername, scope, sorting, offset, limit);
    }
    ListSpacesKey listKey = new ListSpacesKey(getUserSpacesCacheKey(viewerUsername, profileOwnerUsername, scope, sorting),
                                              offset,
                                              limit);
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      return buildIds(CachedSpaceStorage.super.getUserSpaces(viewerUsername,
                                                             profileOwnerUsername,
                                                             scope,
                                                             sorting,
                                                             offset,
                                                             limit));
    }, listKey);
    return buildSpaces(keys);
  }

  /**
   * {@inheritDoc}
   * <p>
   * Cached for every page, unlike the listing above: the count carries neither an
   * offset nor a limit dimension, so it adds at most one entry per (owner,
   * viewer, scope) — and in {@code social.SpacesCountCache}, a budget of its own,
   * separate from the listing cache. It is offered to REST callers through the
   * {@code returnSize} parameter; no product screen issues it today — the widget
   * displays no total and the "See all" drawer paginates with an extra row
   * instead (eXIP 7.3.0.18, note 50524 §2 query budget).
   * Recomputing it means a full {@code COUNT(DISTINCT s.id)} over the membership
   * scan, reasoned to be the more expensive of the two — not measured here, the
   * unit suite proves the statement executes, not what it costs.
   */
  @Override
  public int countUserSpaces(String viewerUsername, String profileOwnerUsername, UserSpacesScope scope) {
    validateUserSpacesArguments(viewerUsername, profileOwnerUsername);
    SpaceFilterKey key = getUserSpacesCacheKey(viewerUsername, profileOwnerUsername, scope, null);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.countUserSpaces(viewerUsername,
                                                                                                     profileOwnerUsername,
                                                                                                     scope)),
                                      key)
                                 .build();
  }

  /**
   * Builds the cache key of the profile spaces listing. The two access-control
   * discriminators are explicit key fields: the viewer is
   * {@code SpaceFilterKey#getViewerId()} and the effective scope is
   * {@code SpaceFilterKey#getType()}. Only the sorting rides the folded filter
   * hash, since it does not decide what a viewer may see.
   * <p>
   * The scope goes through {@link #normalizeUserSpacesScope(UserSpacesScope)},
   * the same method the predicate builder uses, so a missing scope cannot be
   * restrictive in the query and permissive in the key — that disagreement would
   * serve the wide listing to a caller whose predicate asked for the narrow one.
   */
  private SpaceFilterKey getUserSpacesCacheKey(String viewerUsername,
                                               String profileOwnerUsername,
                                               UserSpacesScope scope,
                                               Sorting sorting) {
    SpaceFilter sortingFilter = new SpaceFilter();
    sortingFilter.setSorting(sorting);
    return new SpaceFilterKey(profileOwnerUsername,
                              viewerUsername,
                              sortingFilter,
                              normalizeUserSpacesScope(scope) == UserSpacesScope.ALL ? SpaceType.USER_SPACES_ALL
                                                                                     : SpaceType.USER_SPACES_COMMON);
  }

  @Override
  public int getPendingSpacesByFilterCount(final String userId, final SpaceFilter spaceFilter) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.PENDING);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getPendingSpacesByFilterCount(userId,
                                                                                                                   spaceFilter)),
                                      key)
                                 .build();

  }

  @Override
  public List<Space> getPendingSpacesByFilter(
                                              final String userId,
                                              final SpaceFilter spaceFilter,
                                              final long offset,
                                              final long limit) {

    //
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.PENDING);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got =
                      CachedSpaceStorage.super.getPendingSpacesByFilter(userId,
                                                                        spaceFilter,
                                                                        offset,
                                                                        limit);
      return buildIds(got);
    }, listKey);

    //
    return

    buildSpaces(keys);

  }

  @Override
  public int getInvitedSpacesByFilterCount(final String userId, final SpaceFilter spaceFilter) {
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.INVITED);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getInvitedSpacesByFilterCount(userId,
                                                                                                                   spaceFilter)),
                                      key)
                                 .build();

  }

  @Override
  public List<Space> getInvitedSpacesByFilter(final String userId,
                                              final SpaceFilter spaceFilter,
                                              final long offset,
                                              final long limit) {

    //
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.INVITED);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got =
                      CachedSpaceStorage.super.getInvitedSpacesByFilter(userId,
                                                                        spaceFilter,
                                                                        offset,
                                                                        limit);
      return buildIds(got);
    }, listKey);

    //
    return

    buildSpaces(keys);

  }

  @Override
  public int getAccessibleSpacesByFilterCount(final String userId, final SpaceFilter spaceFilter) {
    //
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.ACCESSIBLE);

    //
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getAccessibleSpacesByFilterCount(userId,
                                                                                                                      spaceFilter)),
                                      key)
                                 .build();

  }

  @Override
  public int getVisibleSpacesCount(final String userId, final SpaceFilter spaceFilter) throws SpaceStorageException {
    //
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.VISIBLE);

    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getVisibleSpacesCount(userId,
                                                                                                           spaceFilter)),
                                      key)
                                 .build();
  }

  @Override
  public List<Space> getAccessibleSpacesByFilter(
                                                 final String userId,
                                                 final SpaceFilter spaceFilter,
                                                 final long offset,
                                                 final long limit) {

    //
    SpaceFilterKey key = new SpaceFilterKey(userId, spaceFilter, SpaceType.ACCESSIBLE);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got =
                      CachedSpaceStorage.super.getAccessibleSpacesByFilter(userId,
                                                                           spaceFilter,
                                                                           offset,
                                                                           limit);
      return buildIds(got);
    }, listKey);

    //
    return

    buildSpaces(keys);

  }

  @Override
  public int getAllSpacesByFilterCount(final SpaceFilter spaceFilter) {
    SpaceFilterKey key = new SpaceFilterKey(null, spaceFilter, null);
    return spacesCountFutureCache.get(() -> new IntegerData(CachedSpaceStorage.super.getAllSpacesByFilterCount(spaceFilter)), key)
                                 .build();

  }

  @Override
  public List<Space> getSpacesByFilter(final SpaceFilter spaceFilter, final long offset, final long limit) {

    SpaceFilterKey key = new SpaceFilterKey(spaceFilter == null ? null : spaceFilter.getRemoteId(), spaceFilter, null);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got = CachedSpaceStorage.super.getSpacesByFilter(spaceFilter,
                                                                   offset,
                                                                   limit);
      return buildIds(got);
    }, listKey);

    //
    return

    buildSpaces(keys);

  }

  @Override
  public Space getSpaceById(long id) throws SpaceStorageException {

    //
    SpaceKey key = new SpaceKey(id);

    //
    SpaceData data = spaceFutureCache.get(() -> {
      Space space = CachedSpaceStorage.super.getSpaceById(id);
      if (space != null) {
        putSpaceInCacheIfNotExists(space);
        return new SpaceData(space);
      } else {
        return null;
      }
    }, key);

    if (data != null) {
      return data.build();
    } else {
      return null;
    }

  }

  @Override
  public Space getSpaceByPrettyName(final String spacePrettyName) throws SpaceStorageException {

    //
    SpaceRefKey refKey = new SpaceRefKey(spacePrettyName);

    //
    SpaceKey key = spaceRefFutureCache.get(() -> {
      Space space = CachedSpaceStorage.super.getSpaceByPrettyName(spacePrettyName);
      if (space != null) {
        return putSpaceInCacheIfNotExists(space);
      } else {
        return SpaceKey.NULL_OBJECT;
      }
    }, refKey);

    //
    if (key != null && key != SpaceKey.NULL_OBJECT && key.getId() > 0) {
      return getSpaceById(key.getId());
    } else {
      return null;
    }

  }

  @Override
  public Space getSpaceByGroupId(final String groupId) throws SpaceStorageException {

    //
    SpaceRefKey refKey = new SpaceRefKey(null, groupId);

    //
    SpaceKey key = spaceRefFutureCache.get(() -> {
      Space space = CachedSpaceStorage.super.getSpaceByGroupId(groupId);
      if (space != null) {
        return putSpaceInCacheIfNotExists(space);
      } else {
        return SpaceKey.NULL_OBJECT;
      }
    }, refKey);

    //
    if (key != null && key != SpaceKey.NULL_OBJECT && key.getId() > 0) {
      return getSpaceById(key.getId());
    } else {
      return null;
    }

  }

  @Override
  public void updateSpaceAccessed(String remoteId, Space space) throws SpaceStorageException {
    try {
      super.updateSpaceAccessed(remoteId, space);
      // The lists of the spaces the user accessed last go from every node: the
      // lists of the other users stay
      spacesCache.select(new LastAccessedSpacesCacheSelector(remoteId));
    } catch (Exception e) {
      LOG.error("Cannot record the visit of {} to space {}", remoteId, space.getId(), e);
    }
  }

  @Override
  public List<Space> getLastAccessedSpace(final SpaceFilter filter,
                                          final int offset,
                                          final int limit) throws SpaceStorageException {
    //
    SpaceFilterKey key = new SpaceFilterKey(filter.getRemoteId(), filter, SpaceType.LATEST_ACCESSED);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got = CachedSpaceStorage.super.getLastAccessedSpace(filter,
                                                                      offset,
                                                                      limit);
      return buildIds(got);
    }, listKey);
    return buildSpaces(keys);
  }

  @Override
  public List<Space> getLastSpaces(final int limit) {
    SpaceFilter filter = new SpaceFilter();
    filter.setSorting(new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC));

    SpaceFilterKey key = new SpaceFilterKey(null, filter, null);
    ListSpacesKey listKey = new ListSpacesKey(key, 0, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<Space> got = CachedSpaceStorage.super.getLastSpaces(limit);
      return buildIds(got);
    },
                                                listKey);

    //
    return buildSpaces(keys);
  }

  @Override
  public List<String> getMemberRoleSpaceIdentityIds(String identityId, int offset, int limit) throws SpaceStorageException {
    //
    SpaceFilterKey key = new SpaceFilterKey(identityId, null, SpaceType.MEMBER_IDENTITY_IDS);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<String> got =
                       CachedSpaceStorage.super.getMemberRoleSpaceIdentityIds(identityId,
                                                                              offset,
                                                                              limit);
      return buildListIdentityIds(got);
    }, listKey);

    //
    return buildIds(keys);
  }

  @Override
  public List<String> getMemberRoleSpaceIds(String identityId, int offset, int limit) throws SpaceStorageException {
    //
    SpaceFilterKey key = new SpaceFilterKey(identityId, null, SpaceType.MEMBER_IDS);
    ListSpacesKey listKey = new ListSpacesKey(key, offset, limit);

    //
    ListSpacesData keys = spacesFutureCache.get(() -> {
      if (limit == 0) {
        return buildIds(Collections.emptyList());
      }
      List<String> got = CachedSpaceStorage.super.getMemberRoleSpaceIds(identityId,
                                                                        offset,
                                                                        limit);
      return buildListIdentityIds(got);
    }, listKey);

    //
    return buildIds(keys);
  }

  @Override
  public Map<Long, Long> countSpacesByTemplate() {
    return spacesCountByTemplateFutureCache.get(() -> new HashMap<>(super.countSpacesByTemplate()),
                                                EMPTY_SPACE_KEY);
  }

  public void clearSpaceCached(String spaceId) {
    SpaceKey cacheKey = new SpaceKey(Long.parseLong(spaceId));
    SpaceData cachedSpace = spaceCache.get(cacheKey);
    if (cachedSpace != null) {
      Space space = cachedSpace.build();
      spaceCache.remove(cacheKey);
      cleanRef(space);
    }
    clearSpaceCache();
    clearIdentityCache();
  }

  public void clearCaches() {
    spaceCache.clearCache();
    spacesCountCache.clearCache();
    spacesCountByTemplateCache.clearCache();
    spacesCache.clearCache();
    spaceRefCache.clearCache();
    identitiesCache.clearCache();
  }

  private SpaceKey putSpaceInCacheIfNotExists(Space space) {
    SpaceKey key = new SpaceKey(space.getSpaceId());
    if (spaceCache.get(key) == null) {
      spaceCache.putLocal(key, new SpaceData(space));
    }
    SpaceRefKey refKey = new SpaceRefKey(null, space.getGroupId());
    if (spaceRefCache.get(refKey) == null) {
      spaceRefCache.putLocal(refKey, key);
    }
    refKey = new SpaceRefKey(space.getPrettyName());
    if (spaceRefCache.get(refKey) == null) {
      spaceRefCache.putLocal(refKey, key);
    }
    return key;
  }

  private CachedActivityStorage getCachedActivityStorage() {
    if (cachedActivityStorage == null) {
      cachedActivityStorage = PortalContainer.getInstance()
                                             .getComponentInstanceOfType(CachedActivityStorage.class);
    }
    return cachedActivityStorage;
  }

  private void cleanRef(Space removed) {
    if (removed == null) {
      return;
    }
    spaceRefCache.remove(new SpaceRefKey(removed.getPrettyName()));
    spaceRefCache.remove(new SpaceRefKey(null, removed.getGroupId()));

    spaceRefFutureCache.remove(new SpaceRefKey(removed.getPrettyName()));
    spaceRefFutureCache.remove(new SpaceRefKey(null, removed.getGroupId()));
  }

  /**
   * @return true when the cached space, if there is one, lists the user as the
   *         statuses say
   */
  private boolean isCachedAs(SpaceKey key, String userId, Set<SpaceMembershipStatus> statuses) {
    SpaceData data = spaceCache.get(key);
    if (data == null) {
      return true;
    }
    Space space = data.build();
    return ArrayUtils.contains(space.getMembers(), userId) == statuses.contains(SpaceMembershipStatus.MEMBER)
        && ArrayUtils.contains(space.getManagers(), userId) == statuses.contains(SpaceMembershipStatus.MANAGER)
        && ArrayUtils.contains(space.getRedactors(), userId) == statuses.contains(SpaceMembershipStatus.REDACTOR)
        && ArrayUtils.contains(space.getPublishers(), userId) == statuses.contains(SpaceMembershipStatus.PUBLISHER)
        && ArrayUtils.contains(space.getInvitedUsers(), userId) == statuses.contains(SpaceMembershipStatus.INVITED)
        && ArrayUtils.contains(space.getPendingUsers(), userId) == statuses.contains(SpaceMembershipStatus.PENDING);
  }

  private void clearIdentityCache() {
    try {
      identitiesCache.select(new IdentityCacheSelector(SpaceIdentityProvider.NAME));
    } catch (Exception e) {
      LOG.error("Error deleting cache entries of provider type 'Space Identities'", e);
    }
  }

  private void clearSpaceCache() {
    try {
      spacesCache.clearCache();
      spacesCountCache.clearCache();
      spacesCountByTemplateCache.clearCache();
    } catch (Exception e) {
      LOG.error("Error deleting space caches", e);
    }
  }

}
