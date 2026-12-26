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
package org.exoplatform.social.core.jpa.storage.dao.jpa;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.persistence.ExoTransactional;
import org.exoplatform.commons.persistence.impl.GenericDAOJPAImpl;
import org.exoplatform.social.core.activity.ActivityFilter;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.dao.ConnectionDAO;
import org.exoplatform.social.core.jpa.storage.entity.ActivityEntity;
import org.exoplatform.social.core.jpa.storage.entity.StreamType;
import org.exoplatform.social.core.relationship.model.Relationship.Type;
import org.exoplatform.social.core.storage.ActivityStorageException;

import jakarta.persistence.NoResultException;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;

public class ActivityDAOImpl extends GenericDAOJPAImpl<ActivityEntity, Long> implements ActivityDAO {

  /**
   * The items that give its date to a post, not the ones of its reactions.
   * Written in the queries: Hibernate translates a query to SQL again at each
   * call when one of its parameters is a list
   */
  private static final String           MAIN_STREAM_TYPES         =
                                                          Stream.of(StreamType.SPACE, StreamType.POSTER)
                                                                .map(type -> StreamType.class.getName() + "." + type.name())
                                                                .collect(Collectors.joining(", ", "(", ")"));

  private static final String           ACTIVITY_POSTER_ID        = "posterId";

  private static final String           ACTIVITY_ID_PARAM         = "activityId";

  private static final String           ACTIVITY_PROVIDER_ID      = "providerId";

  private static final String           USER_PROVIDER_ID          = "userProviderId";

  private static final String           SPACE_PROVIDER_ID         = "spaceProviderId";

  private static final String           ACTIVITY_OWNER_IDS        = "ownerIds";

  private static final String           CONTENT_WRITER_OWNER_IDS  = "contentWriterOwnerIds";

  public static final String            CATEGORY_IDS              = "categoryIds";

  public static final String            EXCLUDED_CATEGORY_IDS     = "excludedCategoryIds";

  private static final String           STREAM_TYPE               = "streamType";

  private static final String           QUERY_FILTER_FIND_PREFIX  = "SocActivity.findAllActivities";

  private static final String           QUERY_FILTER_COUNT_PREFIX = "SocActivity.countAllActivities";

  private static final String           ITEM_OWNER_IDS            = "itemOwnerIds";

  private static final String           ITEMS_LIMIT               = "itemsLimit";

  /**
   * The newest items of some streams, that the database reads once for the
   * posts and for their count. NULLS LAST would keep PostgreSQL from following
   * the index, and the dates are never null
   */
  private static final String           NEWEST_ITEMS_QUERY        =
                                                           "WITH newestItem AS (SELECT i.activityId AS activityId, i.updatedDate AS updatedDate"
                                                               + " FROM SocStreamItem i"
                                                               + " WHERE %s AND i.streamType IN " + MAIN_STREAM_TYPES
                                                               + " ORDER BY i.updatedDate DESC, i.activityId DESC LIMIT :itemsLimit) ";

  /**
   * The place, in a post read from the newest items, of the number of items read
   */
  private static final int              ITEMS_COUNT_INDEX         = 3;

  /**
   * The place of the pin date in a post read
   */
  private static final int              PIN_DATE_INDEX            = 1;

  /**
   * The items read to find a page of posts: two for each post until the end of
   * the page, plus this margin for the posts that the viewer can't see
   */
  private static final int              NEWEST_ITEMS_MARGIN       = 200;

  /**
   * How many times more items are read when the first ones hold too few posts
   */
  private static final int              NEWEST_ITEMS_GROWTH       = 10;

  /**
   * A page that ends after this number of posts isn't looked for in the newest
   * items
   */
  private static final int              NEWEST_ITEMS_MAX_POSTS    = 10000;

  private final Map<String, Boolean>    filterNamedQueries        = new HashMap<>();

  private final ConnectionDAO           connectionDAO;

  private final ShortStreams            shortStreams;

  public ActivityDAOImpl(ConnectionDAO connectionDAO) {
    this(connectionDAO, System::currentTimeMillis);
  }

  /**
   * @param clock gives the current time in milliseconds
   */
  ActivityDAOImpl(ConnectionDAO connectionDAO, LongSupplier clock) {
    this.connectionDAO = connectionDAO;
    this.shortStreams = new ShortStreams(clock);
  }

  public List<Long> getActivities(Identity owner, Identity viewer, long offset, long limit) throws ActivityStorageException {
    long ownerId = Long.parseLong(owner.getId());

    TypedQuery<Tuple> query = null;
    if (viewer != null && !viewer.getId().equals(owner.getId())) {
      // if viewer is different from owner
      // get activities of type 'organization' where:
      // owner is the creator of activity
      // owner has reacted on any other activity
      // outside space activities
      query = getEntityManager().createNamedQuery("SocActivity.getActivityByOwnerAndProviderId", Tuple.class);
      query.setParameter(ACTIVITY_PROVIDER_ID, OrganizationIdentityProvider.NAME);
    } else {
      // if viewer the owner
      // get all his activities including spaces activities
      query = getEntityManager().createNamedQuery("SocActivity.getActivityByOwner", Tuple.class);
    }
    query.setParameter("owners", Collections.singleton(ownerId));
    if (limit > 0) {
      query.setFirstResult(offset > 0 ? (int) offset : 0);
      query.setMaxResults((int) limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public List<Long> getScheduledActivityIds(long dueTime, int offset, int limit) {
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getScheduledActivityIds", Long.class);
    query.setParameter("dueTime", dueTime);
    if (limit > 0) {
      query.setFirstResult(Math.max(offset, 0));
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  @Override
  @ExoTransactional
  public boolean claimScheduledActivity(long activityId, long publishTime) {
    Query query = getEntityManager().createNamedQuery("SocActivity.publishScheduledActivity");
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    query.setParameter("publishTime", publishTime);
    boolean claimed = query.executeUpdate() > 0;
    if (claimed) {
      // The bulk update bypasses the persistence context: refresh the entity
      // so that callers of the current transaction don't read a stale state
      ActivityEntity activityEntity = getEntityManager().find(ActivityEntity.class, activityId);
      if (activityEntity != null) {
        getEntityManager().refresh(activityEntity);
      }
    }
    return claimed;
  }

  @Override
  public List<String> getUserIdsActivities(Identity owner, long offset, long limit) throws ActivityStorageException {
    long ownerId = Long.parseLong(owner.getId());

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getActivityIdsByOwner", Tuple.class);
    query.setParameter("owner", ownerId);
    if (limit > 0) {
      query.setFirstResult(offset > 0 ? (int)offset : 0);
      query.setMaxResults((int)limit);
    }
    return convertActivityEntitiesToIdsString(query.getResultList());
  }

  public List<Long> getActivityFeed(Identity ownerIdentity, int offset, int limit, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getActivityFeed";
    if (connections.isEmpty()) {
      queryName += "NoConnections";
    }

    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    if (!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("owners", owners);

    if (limit > 0) {
      query.setFirstResult(offset > 0 ? offset : 0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public List<Long> getActivityByFilter(ActivityFilter activityFilter, List<String> streamIdentityIds, int offset, int limit) {
    return convertActivityEntitiesToIds(getPostsPage(activityFilter, streamIdentityIds, Math.max(offset, 0), limit));
  }

  @Override
  public List<String> getActivityIdsByFilter(ActivityFilter activityFilter,
                                             List<String> streamIdentityIds,
                                             int offset,
                                             int limit) {
    return convertActivityEntitiesToIdsString(getPostsPage(activityFilter, streamIdentityIds, Math.max(offset, 0), limit));
  }

  @Override
  public int getActivitiesCountByFilter(ActivityFilter activityFilter, List<String> streamIdentityIds) {
    TypedQuery<Long> query = buildQueryFromFilter(activityFilter, streamIdentityIds, Long.class, ActivityFilterScope.COUNT);
    return query.getSingleResult().intValue();
  }

  @Override
  public List<String> getActivityIdsFeed(Identity ownerIdentity,
                                           int offset,
                                           int limit,
                                           List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getActivityIdsFeed";
    if (connections.isEmpty()) {
      queryName += "NoConnections";
    }

    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    if (!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter(STREAM_TYPE, StreamType.POSTER);
    }
    query.setParameter("owners", owners);
    query.setParameter("streamTypes", Arrays.asList(StreamType.POSTER,StreamType.SPACE));

    if (limit > 0) {
      query.setFirstResult(offset > 0 ? offset : 0);
      query.setMaxResults(limit);
    }

    return convertActivityEntitiesToIdsString(query.getResultList());
  }

  public int getNumberOfActivitesOnActivityFeed(Identity ownerIdentity, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getNumberOfActivitesOnActivityFeed";
    if(connections.isEmpty()) {
      queryName += "NoConnections";
    }
    List<Long> owners = new ArrayList<>();
    for (String id : spaceIds) {
      owners.add(Long.parseLong(id));
    }

    owners.add(ownerId);
    
    TypedQuery<Long> query = getEntityManager().createNamedQuery(queryName, Long.class);
    if(!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("owners", owners);

    return query.getSingleResult().intValue();
  }
  
  @Override
  public List<Long> getNewerOnActivityFeed(Identity ownerIdentity, long sinceTime, int limit, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }
    }

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getNewerActivityFeed";
    if (connections.isEmpty()) {
      queryName += "NoConnections";
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    if (!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", owners);

    if (limit > 0) {
      query.setFirstResult(0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  
  @Override
  public int getNumberOfNewerOnActivityFeed(Identity ownerIdentity, long sinceTime, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }
    }

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getNumberOfNewerOnActivityFeed";
    if(connections.isEmpty()) {
      queryName += "NoConnections";
    }
    TypedQuery<Long> query = getEntityManager().createNamedQuery(queryName, Long.class);
    if(!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", owners);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getOlderOnActivityFeed(Identity ownerIdentity, long sinceTime,int limit, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }
    }

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getOlderActivityFeed";
    if (connections.isEmpty()) {
      queryName += "NoConnections";
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    if (!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", owners);

    if (limit > 0) {
      query.setFirstResult(0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public int getNumberOfOlderOnActivityFeed(Identity ownerIdentity, long sinceTime, List<String> spaceIds) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    String queryName = "SocActivity.getNumberOfOlderOnActivityFeed";
    if(connections.isEmpty()) {
      queryName += "NoConnections";
    }

    List<Long> owners = new ArrayList<>();
    owners.add(ownerId);
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (String id : spaceIds) {
        owners.add(Long.valueOf(id));
      }
    }

    TypedQuery<Long> query = getEntityManager().createNamedQuery(queryName, Long.class);
    if(!connections.isEmpty()) {
      query.setParameter("connections", connections);
      query.setParameter("connStreamType", StreamType.POSTER);
    }
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", owners);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getUserActivities(Identity owner,
                                          long offset,
                                          long limit) throws ActivityStorageException {

    return getOwnerActivities(Arrays.asList(owner.getId()), -1, -1, offset, limit);
  }
  
  @Override
  public int getNumberOfUserActivities(Identity ownerIdentity) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfActivitiesByOwner", Long.class);
    query.setParameter("owner", ownerId);

    return query.getSingleResult().intValue();
  }
  
  @Override
  public List<Long> getNewerOnUserActivities(Identity ownerIdentity, long sinceTime, int limit) {
    return getOwnerActivities(Arrays.asList(ownerIdentity.getId()), sinceTime, -1, 0, limit);

  }

  @Override
  public int getNumberOfNewerOnUserActivities(Identity ownerIdentity, long sinceTime) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfNewerActivityByOwner", Long.class);
    query.setParameter("owner", ownerId);
    query.setParameter("sinceTime", sinceTime);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getOlderOnUserActivities(Identity ownerIdentity, long sinceTime, int limit) {
    return getOwnerActivities(Arrays.asList(ownerIdentity.getId()), -1, sinceTime, 0, limit);
  }

  @Override
  public int getNumberOfOlderOnUserActivities(Identity ownerIdentity, long sinceTime) {
    long ownerId = Long.parseLong(ownerIdentity.getId());
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfOlderActivityByOwner", Long.class);
    query.setParameter("owner", ownerId);
    query.setParameter("sinceTime", sinceTime);

    return query.getSingleResult().intValue();
  }

  public List<Long> getSpaceActivities(Identity spaceOwner, long offset, long limit) throws ActivityStorageException {
    return getOwnerActivities(Arrays.asList(spaceOwner.getId()), -1, -1, offset, limit);
  }

  public List<String> getSpaceActivityIds(Identity spaceIdentity, long offset, long limit) throws ActivityStorageException {
    long ownerId = Long.parseLong(spaceIdentity.getId());
    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getSpacesActivityIds", Tuple.class);
    query.setParameter("owners", Collections.singleton(ownerId));
    query.setParameter(STREAM_TYPE, StreamType.SPACE);
    if (limit > 0) {
      query.setFirstResult(offset > 0 ? (int)offset : 0);
      query.setMaxResults((int)limit);
    }
    return convertActivityEntitiesToIdsString(query.getResultList());
  }
  
  @Override
  public int getNumberOfSpaceActivities(Identity spaceIdentity) {
    long ownerId = Long.parseLong(spaceIdentity.getId());
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfActivitiesByOwner", Long.class);
    query.setParameter("owner", ownerId);

    return query.getSingleResult().intValue();
  }
  
  @Override
  public List<Long> getNewerOnSpaceActivities(Identity spaceIdentity, long sinceTime, int limit) {
    return getOwnerActivities(Arrays.asList(spaceIdentity.getId()), sinceTime, -1, 0, limit);
  }

  @Override
  public int getNumberOfNewerOnSpaceActivities(Identity spaceIdentity, long sinceTime) {
    long ownerId = Long.parseLong(spaceIdentity.getId());

    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfNewerOnActivityFeedNoConnections", Long.class);
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", Collections.singleton(ownerId));

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getOlderOnSpaceActivities(Identity spaceIdentity, long sinceTime, int limit) {
    return getOwnerActivities(Arrays.asList(spaceIdentity.getId()), -1, sinceTime, 0, limit);
  }

  @Override
  public int getNumberOfOlderOnSpaceActivities(Identity spaceIdentity, long sinceTime) {
    long ownerId = Long.parseLong(spaceIdentity.getId());

    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfOlderOnActivityFeedNoConnections", Long.class);
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("owners", Collections.singleton(ownerId));

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getUserSpacesActivities(Identity ownerIdentity, int offset, int limit, List<String> spaceIds) {
    if (spaceIds.size() > 0) {
      return getOwnerActivities(spaceIds, -1, -1, offset, limit);
    } else {
      return Collections.emptyList();
    }
  }
  
  @Override
  public List<String> getUserSpacesActivityIds(Identity ownerIdentity,
                                               int offset,
                                               int limit,
                                               List<String> spaceIds) {
    if (spaceIds.size() == 0) {
      return Collections.emptyList();
    } else {
      List<Long> ids = new ArrayList<>();
      for (String id : spaceIds) {
        ids.add(Long.parseLong(id));
      }
      TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getSpacesActivityIds", Tuple.class);

      query.setParameter("owners", ids);
      query.setParameter(STREAM_TYPE, StreamType.SPACE);
      if (limit > 0) {
        query.setFirstResult(offset > 0 ? (int)offset : 0);
        query.setMaxResults((int)limit);
      }

      return convertActivityEntitiesToIdsString(query.getResultList());
    }
  }
  
  public int getNumberOfUserSpacesActivities(Identity ownerIdentity, List<String> spaceIds) {
    if (spaceIds.size() == 0) {
      return 0;
    } else {
      List<Long> owners = new ArrayList<>();
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }

      TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfActivitesOnActivityFeedNoConnections",
                                                                   Long.class);
      query.setParameter("owners", owners);
      return query.getSingleResult().intValue();
    }
  }
  
  @Override
  public List<Long> getNewerOnUserSpacesActivities(Identity ownerIdentity,
                                                       long sinceTime,
                                                       int limit, List<String> spaceIds) {
    if (spaceIds.size() > 0) {
      return getOwnerActivities(spaceIds, sinceTime, -1, 0, limit);
    } else {
      return Collections.emptyList();
    }
  }

  @Override
  public int getNumberOfNewerOnUserSpacesActivities(Identity ownerIdentity, long sinceTime, List<String> spaceIds) {
    if (spaceIds.size() == 0) {
      return 0;
    } else {
      List<Long> owners = new ArrayList<>();
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }

      TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfNewerOnActivityFeedNoConnections",
                                                                   Long.class);
      query.setParameter("sinceTime", sinceTime);
      query.setParameter("owners", owners);
      return query.getSingleResult().intValue();
    }
  }

  @Override
  public List<Long> getOlderOnUserSpacesActivities(Identity ownerIdentity, long sinceTime, int limit, List<String> spaceIds) {
    if (spaceIds.size() > 0) {
      return getOwnerActivities(spaceIds, -1, sinceTime, 0, limit);
    } else {
      return Collections.emptyList();
    }
  }

  @Override
  public int getNumberOfOlderOnUserSpacesActivities(Identity ownerIdentity, long sinceTime, List<String> spaceIds) {
    if (spaceIds.size() == 0) {
      return 0;
    } else {
      List<Long> owners = new ArrayList<>();
      for (String id : spaceIds) {
        owners.add(Long.parseLong(id));
      }

      TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfOlderOnActivityFeedNoConnections",
                                                                   Long.class);
      query.setParameter("sinceTime", sinceTime);
      query.setParameter("owners", owners);
      return query.getSingleResult().intValue();
    }
  }

  @Override
  public List<Long> getActivitiesOfConnections(Identity ownerIdentity, int offset, int limit) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if (connections.isEmpty()) {
      return Collections.emptyList();
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getActivityOfConnection", Tuple.class);
    query.setParameter("connections", connections);
    query.setParameter("connStreamType", StreamType.POSTER);

    if (limit > 0) {
      query.setFirstResult(offset > 0 ? offset : 0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }
  
  @Override
  public List<String> getActivityIdsOfConnections(Identity ownerIdentity, int offset, int limit) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if(connections.isEmpty()) {
      return Collections.emptyList();
    }
    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getActivityIdsOfConnections", Tuple.class);
    query.setParameter("connections", connections.stream().map(id -> id.toString()).collect(Collectors.toSet()));
    query.setParameter("connStreamType", StreamType.POSTER);

    if (limit > 0) {
      query.setFirstResult(offset > 0 ? offset : 0);
      query.setMaxResults(limit);
    }
    return convertActivityEntitiesToIdsString(query.getResultList());
  }

  @Override
  public int getNumberOfActivitiesOfConnections(Identity ownerIdentity) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if (connections.isEmpty()) {
      return 0;
    }
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.numberOfActivitiesOfConnections", Long.class);
    query.setParameter("connections", connections.stream().map(id -> id.toString()).collect(Collectors.toSet()));
    query.setParameter("connStreamType", StreamType.POSTER);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getNewerOnActivitiesOfConnections(Identity ownerIdentity, long sinceTime, long limit) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if (connections.isEmpty()) {
      return Collections.emptyList();
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getNewerActivityOfConnection", Tuple.class);
    query.setParameter("connections", connections);
    query.setParameter("connStreamType", StreamType.POSTER);
    query.setParameter("sinceTime", sinceTime);

    if (limit > 0) {
      query.setFirstResult(0);
      query.setMaxResults((int)limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public int getNumberOfNewerOnActivitiesOfConnections(Identity ownerIdentity, long sinceTime) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if(connections.isEmpty()) {
      return 0;
    }
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfNewerOnActivitiesOfConnections", Long.class);
    query.setParameter("connections", connections);
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("connStreamType", StreamType.POSTER);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getOlderOnActivitiesOfConnections(Identity ownerIdentity, long sinceTime, int limit) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if (connections.isEmpty()) {
      return Collections.emptyList();
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.getOlderActivityOfConnection", Tuple.class);
    query.setParameter("connections", connections);
    query.setParameter("connStreamType", StreamType.POSTER);
    query.setParameter("sinceTime", sinceTime);

    if (limit > 0) {
      query.setFirstResult(0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public int getNumberOfOlderOnActivitiesOfConnections(Identity ownerIdentity, long sinceTime) {
    long ownerId = Long.parseLong(ownerIdentity.getId());

    Set<Long> connections = connectionDAO.getConnectionIds(ownerId, Type.CONFIRMED);

    if(connections.isEmpty()) {
      return 0;
    }
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.getNumberOfOlderOnActivitiesOfConnections", Long.class);
    query.setParameter("connections", connections);
    query.setParameter("sinceTime", sinceTime);
    query.setParameter("connStreamType", StreamType.POSTER);

    return query.getSingleResult().intValue();
  }

  @Override
  public List<Long> getActivitiesByPoster(Identity posterIdentity, int offset, int limit, String... activityTypes) {
    String queryName = "SocActivity.getActivitiesByPoster";
    List<String> types = new ArrayList<>();
    if (activityTypes != null && activityTypes.length > 0) {
      types.addAll(Arrays.asList(activityTypes));
    } else {
      queryName += "NoTypes";
    }

    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    if (!types.isEmpty()) {
      query.setParameter("types", types);
    }
    query.setParameter("owner", posterIdentity.getId());

    if (limit > 0) {
      query.setFirstResult(0);
      query.setMaxResults(limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public int getNumberOfActivitiesByPoster(Identity posterIdentity, String... activityTypes) {
    String queryName = "SocActivity.getNumberOfActivitiesByPoster";
    List<String> types = new ArrayList<String>();
    if (activityTypes != null && activityTypes.length > 0) {
      types.addAll(Arrays.asList(activityTypes));
    } else {
      queryName += "NoTypes";
    }

    TypedQuery<Long> query = getEntityManager().createNamedQuery(queryName, Long.class);
    if (!types.isEmpty()) {
      query.setParameter("types", types);
    }
    query.setParameter("owner", posterIdentity.getId());
    return query.getSingleResult().intValue();
  }
  
  /**
   * Gets the activity's ID only and return the list of this one
   * 
   * @param list Activity's Ids
   * @return
   */
  private List<Long> convertActivityEntitiesToIds(List<Tuple> list) {
    Set<Long> ids = new LinkedHashSet<>();
    if (list == null) return Collections.emptyList();
    for (Tuple t : list) {
      ids.add((long) t.get(0));
    }
    return new LinkedList<>(ids);
  }

  /**
   * Gets the activity's ID only and return the list of this one
   * 
   * @param list Activity's Ids
   * @return
   */
  private List<String> convertActivityEntitiesToIdsString(List<Tuple> list) {
    Set<String> ids = new LinkedHashSet<>();
    if (list == null) return Collections.emptyList();
    for (Tuple t : list) {
      ids.add(String.valueOf(t.get(0)));
    }
    return new LinkedList<>(ids);
  }

  @Override
  public long getNumberOfComments(long activityId) {
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.numberCommentsOfActivity", Long.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    return query.getSingleResult();
  }

  @Override
  public int getNumberOfAllComments(long activityId) {
    TypedQuery<Long> query = getEntityManager().createNamedQuery("SocActivity.numberCommentsAndSubCommentsOfActivity", Long.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    return query.getSingleResult().intValue();
  }

  @Override
  public List<ActivityEntity> findCommentsOfActivities(List<Long> ids) {
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.findCommentsOfActivities", ActivityEntity.class);
    query.setParameter("ids", ids);
    return query.getResultList();
  }
  
  @Override
  public List<Tuple> findSubCommentKeys(List<Long> commentIds) {
    TypedQuery<Tuple> query;
    if (commentIds.size() == 1) {
      query = getEntityManager().createNamedQuery("SocActivity.findSubCommentKeysOfComment", Tuple.class);
      query.setParameter("commentId", commentIds.get(0));
    } else {
      query = getEntityManager().createNamedQuery("SocActivity.findSubCommentKeysOfComments", Tuple.class);
      query.setParameter("ids", commentIds);
    }
    return query.getResultList();
  }

  @Override
  public Map<Long, String> findCommentsAndSubCommentsPosters(Long activityId) {
    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.findCommentsAndSubCommentsPosters", Tuple.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    Map<Long, String> posters = new LinkedHashMap<>();
    query.getResultList().forEach(tuple -> posters.put(tuple.get(0, Long.class), tuple.get(1, String.class)));
    return posters;
  }

  @Override
  public List<ActivityEntity> getComments(long activityId, int offset, int limit, boolean sortDescending) {
    String queryString = sortDescending ? "SocActivity.findLastCommentsOfActivity" : "SocActivity.findCommentsOfActivity";
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery(queryString, ActivityEntity.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    if (limit > 0) {
      query.setFirstResult(offset >= 0 ? offset : 0);
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  @Override
  public List<Tuple> findCommentKeys(long activityId, int offset, int limit, boolean sortDescending) {
    String queryName = sortDescending ? "SocActivity.findLastCommentKeysOfActivity" : "SocActivity.findCommentKeysOfActivity";
    TypedQuery<Tuple> query = getEntityManager().createNamedQuery(queryName, Tuple.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    if (limit > 0) {
      query.setFirstResult(offset >= 0 ? offset : 0);
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  @Override
  public List<Tuple> findCommentKeys(List<Long> activityIds) {
    // Hibernate keeps no plan for a query with a list parameter
    if (activityIds.size() == 1) {
      return findCommentKeys(activityIds.get(0), 0, -1, false);
    }
    TypedQuery<Tuple> query = getEntityManager().createNamedQuery("SocActivity.findCommentKeysOfActivities", Tuple.class);
    query.setParameter("ids", activityIds);
    return query.getResultList();
  }

  @Override
  public List<ActivityEntity> getNewerComments(long activityId, Date sinceTime, int offset, int limit) {
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.findNewerCommentsOfActivity", ActivityEntity.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    query.setParameter("sinceTime", sinceTime != null ? sinceTime.getTime() : 0);
    if (limit > 0) {
      query.setFirstResult(offset >= 0 ? offset : 0);
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  @Override
  public List<ActivityEntity> getOlderComments(long activityId, Date sinceTime, int offset, int limit) {
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.findOlderCommentsOfActivity", ActivityEntity.class);
    query.setParameter(ACTIVITY_ID_PARAM, activityId);
    query.setParameter("sinceTime", sinceTime != null ? sinceTime.getTime() : 0);
    if (limit > 0) {
      query.setFirstResult(offset >= 0 ? offset : 0);
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  @Override
  public ActivityEntity getParentActivity(long commentId) {
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.getParentActivity", ActivityEntity.class);
    query.setParameter("commentId", commentId);
    query.setMaxResults(1);
    try {
      return query.getSingleResult();
    } catch (NoResultException ex) {
      return null;
    }
  }

  @Override
  public List<ActivityEntity> getAllActivities() {
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.getAllActivities", ActivityEntity.class);
    return query.getResultList();
  }

  @Override
  @ExoTransactional
  public void deleteActivitiesByOwnerId(String ownerId) {
    Query query = getEntityManager().createNamedQuery("SocActivity.deleteActivityByOwner");
    query.setParameter("ownerId", ownerId);
    query.executeUpdate();
  }

  public List<Long> getOwnerActivities(List<String> owners, long newerTime, long olderTime,
                                                long offset, long limit) throws ActivityStorageException {

    TypedQuery<Tuple> query;

    if (newerTime > 0) {
      query = getEntityManager().createNamedQuery("SocActivity.getNewerActivityByOwner", Tuple.class);
      query.setParameter("sinceTime", newerTime);
    } else if (olderTime > 0) {
      query = getEntityManager().createNamedQuery("SocActivity.getOlderActivityByOwner", Tuple.class);
      query.setParameter("sinceTime", olderTime);
    } else {
      query = getEntityManager().createNamedQuery("SocActivity.getActivityByOwner", Tuple.class);
    }

    List<Long> ids = new ArrayList<>();
    for (String id : owners) {
      ids.add(Long.parseLong(id));
    }

    query.setParameter("owners", ids);
    if (limit > 0) {
      query.setFirstResult(offset > 0 ? (int)offset : 0);
      query.setMaxResults((int)limit);
    }

    List<Tuple> resultList = query.getResultList();
    return convertActivityEntitiesToIds(resultList);
  }

  @Override
  public List<ActivityEntity> findActivities(List<Long> activityIds) {
    // By primary key: Hibernate keeps no plan for a query with a list parameter
    if (activityIds.size() == 1) {
      ActivityEntity activity = find(activityIds.get(0));
      return activity == null ? Collections.emptyList() : Collections.singletonList(activity);
    }
    TypedQuery<ActivityEntity> query = getEntityManager().createNamedQuery("SocActivity.findActivities", ActivityEntity.class);
    query.setParameter("ids", activityIds);
    return query.getResultList();
  }

  @Override
  public void deleteAll(List<ActivityEntity> entities) {
    if (entities != null) {
      entities = entities.stream().sorted((a1, a2) -> {
        // Safely transform long to int
        long c = a1.getId() - a2.getId();
        if (c > 0) {
          return -1;
        } else if (c < 0) {
          return 1;
        } else {
          return 0;
        }
      }).toList();
      super.deleteAll(entities);
    }
  }

  @Override
  public List<Long> getActivityCategoryIds(Set<Long> streamFeedOwnerIds) {
    return getEntityManager().createNamedQuery("ActivityEntity.getActivityCategoryIds", Long.class)
                             .setParameter("owners", streamFeedOwnerIds)
                             .getResultList();
  }

  @Override
  public List<Long> getActivityCategoryIds(long spaceIdentityId) {
    return getEntityManager().createNamedQuery("ActivityEntity.getActivityCategoryIdsBySpaceId", Long.class)
                             .setParameter("spaceIdentityId", spaceIdentityId)
                             .setParameter(STREAM_TYPE, StreamType.SPACE)
                             .getResultList();

  }

  /**
   * Reads a page of posts. The database can't read all the posts that a viewer
   * sees in the order of their dates, which are in their stream items: it sorts
   * them all for each page. So a page is first looked for in the newest items
   */
  private List<Tuple> getPostsPage(ActivityFilter activityFilter, List<String> streamIdentityIds, int offset, int limit) {
    if (isReadFromNewestItems(activityFilter) && limit > 0 && limit <= NEWEST_ITEMS_MAX_POSTS - offset) {
      int end = offset + limit;
      List<Tuple> posts = getPostsFromNewestItems(activityFilter, streamIdentityIds, end);
      if (posts.size() == end) {
        return posts.subList(offset, end);
      }
    }
    return getPosts(activityFilter,
                    streamIdentityIds,
                    activityFilter.isPinned() ? ActivityFilterScope.PINNED : ActivityFilterScope.ALL,
                    offset,
                    limit);
  }

  /**
   * The other filters keep fewer posts, found by their category, their poster
   * or their pin date
   */
  private boolean isReadFromNewestItems(ActivityFilter activityFilter) {
    return !activityFilter.isScheduled()
        && !activityFilter.isPinned()
        && activityFilter.getUserId() <= 0
        && CollectionUtils.isEmpty(activityFilter.getCategoryIds());
  }

  /**
   * @return the first posts of the stream, fewer than the limit when the newest
   *         items don't tell them all. A post can have no item in its stream:
   *         once all the items of a stream are read, only all its posts tell
   *         its end, and its pinned posts. The number of its items is then kept,
   *         unless they show no post, for the next pages to read all its posts at
   *         once
   */
  private List<Tuple> getPostsFromNewestItems(ActivityFilter activityFilter, List<String> streamIdentityIds, int limit) {
    int itemsLimit = NEWEST_ITEMS_MARGIN + 2 * limit;
    Set<Long> itemOwnerIds = getItemOwnerIds(activityFilter, streamIdentityIds);
    if (shortStreams.isShort(itemOwnerIds, itemsLimit)) {
      return Collections.emptyList();
    }
    List<Tuple> posts = getPostsOfNewestItems(activityFilter, streamIdentityIds, itemsLimit, limit);
    if (posts.isEmpty()) {
      return posts;
    }
    long itemsNumber = posts.getFirst().get(ITEMS_COUNT_INDEX, Long.class);
    if (itemsNumber < itemsLimit) {
      if (!activityFilter.isShowPinned() && posts.size() == limit) {
        // Not kept: these items cost less to read than all the posts
        return posts;
      }
      shortStreams.keep(itemOwnerIds, itemsNumber);
      return Collections.emptyList();
    }
    List<Tuple> pinnedPosts = Collections.emptyList();
    if (activityFilter.isShowPinned()) {
      pinnedPosts = getPosts(activityFilter, streamIdentityIds, ActivityFilterScope.PINNED, 0, limit);
      posts = addPinnedPosts(pinnedPosts, posts, limit);
    }
    if (posts.size() < limit) {
      posts = getPostsOfNewestItems(activityFilter, streamIdentityIds, itemsLimit * NEWEST_ITEMS_GROWTH, limit);
      if (activityFilter.isShowPinned()) {
        posts = addPinnedPosts(pinnedPosts, posts, limit);
      }
    }
    return posts;
  }

  private List<Tuple> getPostsOfNewestItems(ActivityFilter activityFilter,
                                            List<String> streamIdentityIds,
                                            int itemsLimit,
                                            int limit) {
    TypedQuery<Tuple> query = buildQueryFromFilter(activityFilter, streamIdentityIds, Tuple.class, ActivityFilterScope.NEWEST_ITEMS);
    query.setParameter(ITEMS_LIMIT, itemsLimit);
    query.setMaxResults(limit);
    return query.getResultList();
  }

  /**
   * @return all the pinned posts, then the other ones, until the limit
   */
  private List<Tuple> addPinnedPosts(List<Tuple> pinnedPosts, List<Tuple> posts, int limit) {
    return Stream.concat(pinnedPosts.stream(), posts.stream().filter(post -> post.get(PIN_DATE_INDEX) == null))
                 .limit(limit)
                 .toList();
  }

  private List<Tuple> getPosts(ActivityFilter activityFilter,
                               List<String> streamIdentityIds,
                               ActivityFilterScope scope,
                               int offset,
                               int limit) {
    TypedQuery<Tuple> query = buildQueryFromFilter(activityFilter, streamIdentityIds, Tuple.class, scope);
    if (limit > 0) {
      query.setFirstResult(offset);
      query.setMaxResults(limit);
    }
    return query.getResultList();
  }

  /**
   * The newest items hold a post only when it has an item of its stream's owner,
   * or of its poster for the viewer's own posts
   */
  private Set<Long> getItemOwnerIds(ActivityFilter activityFilter, List<String> streamIdentityIds) {
    if (activityFilter.getSpaceIdentityId() > 0) {
      return Collections.singleton(activityFilter.getSpaceIdentityId());
    }
    Set<Long> itemOwnerIds = new LinkedHashSet<>();
    if (activityFilter.getPosterId() > 0) {
      itemOwnerIds.add(activityFilter.getPosterId());
    }
    CollectionUtils.emptyIfNull(streamIdentityIds).forEach(id -> itemOwnerIds.add(Long.parseLong(id)));
    return itemOwnerIds;
  }

  private Set<String> getPostOwnerIds(ActivityFilter activityFilter, List<String> streamIdentityIds) {
    return activityFilter.getSpaceIdentityId() > 0 ? Collections.singleton(String.valueOf(activityFilter.getSpaceIdentityId()))
                                                   : new LinkedHashSet<>(CollectionUtils.emptyIfNull(streamIdentityIds));
  }

  /**
   * The posts of the streams asked, the same rule in all the queries
   */
  private String getPostOwnerClause(ActivityFilter activityFilter, List<String> streamIdentityIds) {
    return getOwnerClause("activity.ownerId", ACTIVITY_OWNER_IDS, getPostOwnerIds(activityFilter, streamIdentityIds));
  }

  private String getItemOwnerClause(String alias, ActivityFilter activityFilter, List<String> streamIdentityIds) {
    return getOwnerClause(alias + ".ownerId", ITEM_OWNER_IDS, getItemOwnerIds(activityFilter, streamIdentityIds));
  }

  /**
   * The date that the newest items give to a post: the one of its newest item
   * in the streams asked. A post without such an item has no date and comes
   * last. Hibernate takes a parameter in the argument of MAX as a list, and
   * HSQLDB fails on a list in FILTER
   */
  private String getNewestItemDate(ActivityFilter activityFilter, List<String> streamIdentityIds) {
    String itemOwnerClause = getItemOwnerClause("item", activityFilter, streamIdentityIds);
    return getItemOwnerIds(activityFilter, streamIdentityIds).size() == 1
                                                                          ? "MAX(item.updatedDate) FILTER (WHERE " + itemOwnerClause + ")"
                                                                          : "MAX(CASE WHEN " + itemOwnerClause + " THEN item.updatedDate END)";
  }

  /**
   * One owner isn't given as a list, so that Hibernate keeps the query's SQL
   */
  private String getOwnerClause(String field, String parameterName, Set<?> ownerIds) {
    return field + (ownerIds.size() == 1 ? " = :" + parameterName : " IN (:" + parameterName + ")");
  }

  private void setOwnerParameter(TypedQuery<?> query, String parameterName, Set<?> ownerIds) {
    query.setParameter(parameterName, ownerIds.size() == 1 ? ownerIds.iterator().next() : ownerIds);
  }

  private <T> TypedQuery<T> buildQueryFromFilter(ActivityFilter activityFilter,
                                                 List<String> streamIdentityIds,
                                                 Class<T> clazz,
                                                 ActivityFilterScope scope) {
    List<String> suffixes = new ArrayList<>();
    List<String> predicates = new ArrayList<>();
    buildPredicates(activityFilter, streamIdentityIds, scope, suffixes, predicates);

    TypedQuery<T> query;
    String queryName = getQueryFilterName(suffixes, scope == ActivityFilterScope.COUNT);
    if (filterNamedQueries.containsKey(queryName)) {
      query = getEntityManager().createNamedQuery(queryName, clazz);
    } else {
      String queryContent = getQueryFilterContent(activityFilter, streamIdentityIds, predicates, scope);
      query = getEntityManager().createQuery(queryContent, clazz);
      getEntityManager().getEntityManagerFactory().addNamedQuery(queryName, query);
      filterNamedQueries.put(queryName, true);
    }

    addQueryFilterParameters(activityFilter, streamIdentityIds, query, scope);
    return query;
  }

  private <T> void addQueryFilterParameters(ActivityFilter activityFilter,
                                            List<String> streamIdentityIds,
                                            TypedQuery<T> query,
                                            ActivityFilterScope scope) {
    if (scope != ActivityFilterScope.COUNT && isReadFromNewestItems(activityFilter)) {
      setOwnerParameter(query, ITEM_OWNER_IDS, getItemOwnerIds(activityFilter, streamIdentityIds));
    }
    if (activityFilter.getSpaceIdentityId() > 0) {
      setOwnerParameter(query, ACTIVITY_OWNER_IDS, getPostOwnerIds(activityFilter, streamIdentityIds));
      if (activityFilter.getUserId() > 0) {
        query.setParameter(ACTIVITY_POSTER_ID, activityFilter.getUserId());
      }
    } else if (activityFilter.getUserId() > 0) {
      query.setParameter(ACTIVITY_POSTER_ID, activityFilter.getUserId());
      query.setParameter(USER_PROVIDER_ID, OrganizationIdentityProvider.NAME);
      if (CollectionUtils.isNotEmpty(streamIdentityIds)) {
        query.setParameter(SPACE_PROVIDER_ID, SpaceIdentityProvider.NAME);
        setOwnerParameter(query, ACTIVITY_OWNER_IDS, getPostOwnerIds(activityFilter, streamIdentityIds));
        if (activityFilter.isScheduled() && CollectionUtils.isNotEmpty(activityFilter.getContentWriterSpaceIdentityIds())) {
          query.setParameter(CONTENT_WRITER_OWNER_IDS, activityFilter.getContentWriterSpaceIdentityIds());
        }
      }
    } else if (activityFilter.getPosterId() == 0) {
      setOwnerParameter(query, ACTIVITY_OWNER_IDS, getPostOwnerIds(activityFilter, streamIdentityIds));
    } else if (CollectionUtils.isEmpty(streamIdentityIds)) {
      query.setParameter(ACTIVITY_POSTER_ID, activityFilter.getPosterId());
      query.setParameter(USER_PROVIDER_ID, OrganizationIdentityProvider.NAME);
    } else {
      query.setParameter(ACTIVITY_POSTER_ID, activityFilter.getPosterId());
      query.setParameter(USER_PROVIDER_ID, OrganizationIdentityProvider.NAME);
      setOwnerParameter(query, ACTIVITY_OWNER_IDS, getPostOwnerIds(activityFilter, streamIdentityIds));
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getCategoryIds())) {
      if (CollectionUtils.isNotEmpty(activityFilter.getExcludedCategoryIds())) {
        activityFilter.getCategoryIds().removeAll(activityFilter.getExcludedCategoryIds());
      }
      query.setParameter(CATEGORY_IDS, activityFilter.getCategoryIds());
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getExcludedCategoryIds())) {
      query.setParameter(EXCLUDED_CATEGORY_IDS, activityFilter.getExcludedCategoryIds());
    }
  }

  private void buildPredicates(ActivityFilter activityFilter,
                               List<String> streamIdentityIds,
                               ActivityFilterScope scope,
                               List<String> suffixes,
                               List<String> predicates) {
    String postOwnerClause = getPostOwnerClause(activityFilter, streamIdentityIds);
    if (activityFilter.getSpaceIdentityId() > 0) {
      if (activityFilter.getUserId() > 0) {
        suffixes.add("PostedSpaceStream");
        predicates.add("activity.posterId = :posterId");
      } else {
        suffixes.add("SpaceStream");
      }
      predicates.add(postOwnerClause);
    } else if (activityFilter.getUserId() > 0) {
      if (activityFilter.isScheduled()
          && CollectionUtils.isNotEmpty(activityFilter.getContentWriterSpaceIdentityIds())
          && CollectionUtils.isNotEmpty(streamIdentityIds)) {
        // Space content writers (managers, redactors and publishers) see the
        // scheduled posts of others in their spaces in addition to their own
        suffixes.add("PostedOrContentWriterSpaceStreams");
        predicates.add("((activity.posterId = :posterId AND (activity.providerId = :userProviderId OR (activity.providerId = :spaceProviderId AND " + postOwnerClause + ")))"
            + " OR (activity.providerId = :spaceProviderId AND activity.ownerId in (:contentWriterOwnerIds)))");
      } else {
        predicates.add("activity.posterId = :posterId");
        if (CollectionUtils.isEmpty(streamIdentityIds)) {
          suffixes.add("PostedActivitiesInUserStreams");
          predicates.add("activity.providerId = :userProviderId");
        } else {
          suffixes.add("PostedActivitiesInAllStreams");
          predicates.add("(activity.providerId = :userProviderId OR (activity.providerId = :spaceProviderId AND " + postOwnerClause + "))");
        }
      }
    } else if (activityFilter.getPosterId() == 0) {
      suffixes.add("SpacesAndConnectionsStream");
      predicates.add(postOwnerClause);
    } else if (CollectionUtils.isEmpty(streamIdentityIds)) {
      suffixes.add("UserStream");
      predicates.add("activity.posterId = :posterId");
      predicates.add("activity.providerId = :userProviderId");
    } else {
      suffixes.add("AllStream");
      predicates.add("(" + postOwnerClause + " OR (activity.posterId = :posterId and activity.providerId = :userProviderId))");
    }
    // One owner changes the text of a query, so its name too. The owners of the
    // items count the poster: one can be alone and not the other
    if (getPostOwnerIds(activityFilter, streamIdentityIds).size() == 1) {
      suffixes.add("OnePostOwner");
    }
    if (getItemOwnerIds(activityFilter, streamIdentityIds).size() == 1) {
      suffixes.add("OneItemOwner");
    }
    if (activityFilter.isPinned()) {
      suffixes.add("Pinned");
      predicates.add("activity.pinned = true");
    }
    if (activityFilter.isShowPinned() && !activityFilter.isScheduled()) {
      // getQueryFilterContent orders pinned activities first: a query name
      // without this suffix would reuse the ORDER BY of the first call built.
      // A count query, which has no ORDER BY, gets it too: the same text
      // registered under a second name
      suffixes.add("PinnedFirst");
    }
    if (scope == ActivityFilterScope.PINNED) {
      suffixes.add("PinnedOnly");
      predicates.add("activity.pinDate IS NOT NULL");
    } else if (scope == ActivityFilterScope.NEWEST_ITEMS) {
      suffixes.add("NewestItems");
    }
    if (activityFilter.isScheduled()) {
      suffixes.add("Scheduled");
      predicates.add("activity.publicationStartTime IS NOT NULL");
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getCategoryIds())) {
      suffixes.add("CategoryIds");
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getExcludedCategoryIds())) {
      suffixes.add("ExcludedCategoryIds");
    }
  }

  private String getQueryFilterName(List<String> suffixes, boolean count) {
    String queryName;
    if (suffixes.isEmpty()) {
      queryName = count ? QUERY_FILTER_COUNT_PREFIX : QUERY_FILTER_FIND_PREFIX;
    } else {
      queryName = (count ? QUERY_FILTER_COUNT_PREFIX : QUERY_FILTER_FIND_PREFIX) + "By" + StringUtils.join(suffixes, "By");
    }
    return queryName;
  }

  private String getQueryFilterContent(ActivityFilter activityFilter,
                                       List<String> streamIdentityIds,
                                       List<String> predicates,
                                       ActivityFilterScope scope) {
    boolean count = scope == ActivityFilterScope.COUNT;
    boolean scheduled = activityFilter.isScheduled();
    // A post listed by several items comes once, at one date. Not for the
    // included categories: PostgreSQL would read all their posts for each page
    boolean grouped = CollectionUtils.isEmpty(activityFilter.getCategoryIds());
    String querySelect;
    if (count) {
      querySelect = "SELECT COUNT(DISTINCT activity.id)";
    } else if (scheduled) {
      querySelect = "SELECT DISTINCT(activity.id), activity.publicationStartTime";
    } else if (scope == ActivityFilterScope.NEWEST_ITEMS) {
      querySelect = NEWEST_ITEMS_QUERY.formatted(getItemOwnerClause("i", activityFilter, streamIdentityIds))
          + "SELECT activity.id, activity.pinDate, MAX(item.updatedDate) updatedDate,"
          + " (SELECT COUNT(n.activityId) FROM newestItem n)";
    } else if (grouped) {
      // Same date in all the reads of a stream, so that its pages follow one order
      String date = isReadFromNewestItems(activityFilter) ? getNewestItemDate(activityFilter, streamIdentityIds)
                                                          : "MAX(item.updatedDate)";
      querySelect = "SELECT activity.id, activity.pinDate, " + date + " updatedDate";
    } else {
      querySelect = "SELECT DISTINCT(activity.id), activity.pinDate, item.updatedDate updatedDate";
    }

    String orderBy;
    if (scheduled) {
      // From the closest schedule to the farthest one, then from the most
      // recently created to the oldest one when scheduled at the same time
      orderBy = " ORDER BY activity.publicationStartTime ASC, activity.id DESC";
    } else {
      orderBy = (grouped ? " GROUP BY activity.id, activity.pinDate" : "")
          + " ORDER BY " + (activityFilter.isShowPinned() ? "activity.pinDate DESC NULLS LAST, " : "")
          + "updatedDate DESC NULLS LAST, activity.id DESC";
    }

    if (scope == ActivityFilterScope.NEWEST_ITEMS) {
      querySelect += " FROM newestItem item INNER JOIN SocActivity activity ON activity.id = item.activityId";
    } else {
      querySelect += " FROM SocActivity activity";
      if (!count && !scheduled) {
        querySelect += " INNER JOIN activity.streamItems item ON item.streamType IN " + MAIN_STREAM_TYPES;
      }
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getCategoryIds())) {
      querySelect += " INNER JOIN activity.categories catInclude ON catInclude.categoryId IN :categoryIds";
    }
    if (CollectionUtils.isNotEmpty(activityFilter.getExcludedCategoryIds())) {
      querySelect += " LEFT JOIN activity.categories catExclude ON catExclude.categoryId IN :excludedCategoryIds";
    }

    // A scheduled activity is hidden until its publication: the hidden
    // exclusion doesn't apply to the scheduled stream
    querySelect += scheduled ? " WHERE activity.parent IS NULL"
                             : " WHERE activity.hidden = false AND activity.parent IS NULL";

    if (CollectionUtils.isNotEmpty(activityFilter.getExcludedCategoryIds())) {
      querySelect += " AND catExclude.categoryId IS NULL";
    }

    String queryContent;
    if (predicates.isEmpty()) {
      queryContent = querySelect;
    } else {
      queryContent = querySelect + " AND " + StringUtils.join(predicates, " AND ");
    }
    if (!count) {
      queryContent = queryContent + orderBy;
    }
    return queryContent;
  }

}
