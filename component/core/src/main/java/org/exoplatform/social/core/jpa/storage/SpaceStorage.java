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
package org.exoplatform.social.core.jpa.storage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.persistence.ExoTransactional;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.search.XSpaceFilter;
import org.exoplatform.social.core.jpa.storage.dao.ActivityDAO;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.jpa.storage.dao.SpaceExternalInvitationDAO;
import org.exoplatform.social.core.jpa.storage.dao.SpaceMemberDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.SpaceDAO;
import org.exoplatform.social.core.jpa.storage.entity.SpaceEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceExternalInvitationEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceMemberEntity;
import org.exoplatform.social.core.model.SpaceExternalInvitation;
import org.exoplatform.social.core.search.Sorting;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.SpaceFilter;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.storage.SpaceStorageException;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.web.security.Token;
import org.exoplatform.web.security.security.CookieTokenService;
import org.exoplatform.web.security.security.RemindPasswordTokenService;

import io.meeds.common.ContainerTransactional;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.constant.UserSpacesScope;
import io.meeds.social.space.model.MembershipChange;
import io.meeds.social.space.model.MembershipChangeResult;

import jakarta.persistence.Tuple;

public class SpaceStorage {

  private static final String        DEFAULT_BANNER_URL         = "/social/images/defaultSpaceBanner.webp";

  /** Logger */
  private static final Log           LOG                        = ExoLogger.getLogger(SpaceStorage.class);

  private static final int           IN_CLAUSE_SIZE             = 1000;

  /** Statuses that no list of members of {@link Space} holds */
  private static final Set<SpaceMembershipStatus> UNLISTED_STATUSES = EnumSet.of(SpaceMembershipStatus.IGNORED,
                                                                                 SpaceMembershipStatus.DISABLED);

  private static final String        SPACE_METADATA_OBJECT_TYPE = "space";

  private SpaceDAO                   spaceDAO;

  private SpaceMemberDAO             spaceMemberDAO;

  private IdentityDAO                identityDAO;

  private IdentityStorage            identityStorage;

  private ActivityDAO                activityDAO;

  private SpaceExternalInvitationDAO spaceExternalInvitationDAO;

  private FavoriteService            favoriteService;

  private RemindPasswordTokenService remindPasswordTokenService;

  public SpaceStorage(SpaceDAO spaceDAO, // NOSONAR
                      SpaceMemberDAO spaceMemberDAO,
                      IdentityStorage identityStorage,
                      IdentityDAO identityDAO,
                      ActivityDAO activityDAO,
                      SpaceExternalInvitationDAO spaceExternalInvitationDAO,
                      FavoriteService favoriteService,
                      RemindPasswordTokenService remindPasswordTokenService) {
    this.spaceDAO = spaceDAO;
    this.identityStorage = identityStorage;
    this.spaceMemberDAO = spaceMemberDAO;
    this.identityDAO = identityDAO;
    this.activityDAO = activityDAO;
    this.spaceExternalInvitationDAO = spaceExternalInvitationDAO;
    this.favoriteService = favoriteService;
    this.remindPasswordTokenService = remindPasswordTokenService;
  }

  @ExoTransactional
  public void deleteSpace(String id) throws SpaceStorageException {
    SpaceEntity entity = spaceDAO.find(Long.parseLong(id));
    if (entity != null) {
      Identity spaceIdentity = identityStorage.findIdentity(SpaceIdentityProvider.NAME, entity.getPrettyName());
      if (spaceIdentity == null) {
        LOG.warn("Space with pretty name '{}' hasn't a related identity", entity.getPrettyName());
      } else {
        identityDAO.hardDeleteIdentity(Long.parseLong(spaceIdentity.getId()));
        activityDAO.deleteActivitiesByOwnerId(spaceIdentity.getId());
      }
      spaceDAO.delete(entity);
      LOG.debug("Space {} removed", entity.getPrettyName());
    }
  }

  public List<Space> getAccessibleSpaces(String userId) throws SpaceStorageException {
    return getAccessibleSpaces(userId, 0, -1);
  }

  public List<Space> getAccessibleSpaces(String userId, long offset, long limit) throws SpaceStorageException {
    return getAccessibleSpacesByFilter(userId, null, offset, limit);
  }

  public List<Space> getAccessibleSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(userId,
                     SpaceMembershipStatus.MEMBER,
                     spaceFilter,
                     offset,
                     limit);
  }

  public int getAccessibleSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    return getSpacesCount(userId, SpaceMembershipStatus.MEMBER, spaceFilter);
  }

  public int getAccessibleSpacesCount(String userId) throws SpaceStorageException {
    return getAccessibleSpacesByFilterCount(userId, null);
  }

  public List<Space> getAllSpaces() throws SpaceStorageException {
    return getSpaces(0, -1);
  }

  public int getAllSpacesByFilterCount(SpaceFilter spaceFilter) {
    return getSpacesCount(null, null, spaceFilter);
  }

  public int getAllSpacesCount() throws SpaceStorageException {
    return getAllSpacesByFilterCount(null);
  }

  public List<Space> getInvitedSpaces(String userId) throws SpaceStorageException {
    return getInvitedSpaces(userId, 0, -1);
  }

  public List<Space> getInvitedSpaces(String userId, long offset, long limit) throws SpaceStorageException {
    return getInvitedSpacesByFilter(userId, null, offset, limit);
  }

  public List<Space> getInvitedSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(userId, SpaceMembershipStatus.INVITED, spaceFilter, offset, limit);
  }

  public int getInvitedSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    return getSpacesCount(userId, SpaceMembershipStatus.INVITED, spaceFilter);
  }

  public int getInvitedSpacesCount(String userId) throws SpaceStorageException {
    return getInvitedSpacesByFilterCount(userId, null);
  }

  public List<Space> getLastAccessedSpace(SpaceFilter spaceFilter, int offset, int limit) throws SpaceStorageException {
    XSpaceFilter xFilter = new XSpaceFilter();
    xFilter.setSpaceFilter(spaceFilter);
    xFilter.setLastAccess(true);
    return getSpaces(spaceFilter.getRemoteId(), SpaceMembershipStatus.MEMBER, xFilter, offset, limit);
  }

  public int getLastAccessedSpaceCount(SpaceFilter spaceFilter) throws SpaceStorageException {
    return getMemberSpacesByFilterCount(spaceFilter.getRemoteId(), spaceFilter);
  }

  public List<Space> getLastSpaces(int limit) {
    List<Long> ids = spaceDAO.getLastSpaces(limit);
    return buildList(ids);
  }

  public List<Space> getManagerSpaces(String userId, long offset, long limit) {
    return getManagerSpacesByFilter(userId, null, offset, limit);
  }

  public List<Space> getManagerSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(userId, SpaceMembershipStatus.MANAGER, spaceFilter, offset, limit);
  }

  public int getManagerSpacesCount(String userId) {
    return getManagerSpacesByFilterCount(userId, null);
  }

  public int getManagerSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    return getSpacesCount(userId, SpaceMembershipStatus.MANAGER, spaceFilter);
  }

  public List<String> getSpaceIdentityIdsByUserRole(String remoteId, String status, int offset, int limit) {
    SpaceMembershipStatus spaceMemberStatus = SpaceMembershipStatus.valueOf(status.toUpperCase());
    List<Long> spaceIdentityIds = spaceMemberDAO.getSpaceIdentityIdsByUserRole(remoteId, spaceMemberStatus, offset, limit);

    List<String> ids = new LinkedList<>();
    if (spaceIdentityIds != null && !spaceIdentityIds.isEmpty()) {
      for (Long spaceId : spaceIdentityIds) {
        ids.add(String.valueOf(spaceId));
      }
    }
    return ids;
  }

  public List<String> getFavoriteSpaceIdentityIds(String userIdentityId, SpaceFilter spaceFilter, int offset, int limit) {
    List<Space> spaces = getFavoriteSpacesByFilter(userIdentityId, spaceFilter, offset, limit);

    List<String> ids = new LinkedList<>();
    if (!CollectionUtils.isEmpty(spaces)) {
      for (Space space : spaces) {
        Identity spaceIdentity = identityStorage.findIdentity(SpaceIdentityProvider.NAME, space.getPrettyName());
        if (spaceIdentity != null) {
          ids.add(String.valueOf(spaceIdentity.getId()));
        }
      }
    }
    return ids;
  }

  public List<String> getMemberRoleSpaceIdentityIds(String identityId, int offset, int limit) throws SpaceStorageException {
    Identity identity = identityStorage.findIdentityById(identityId);
    List<Long> spaceIds = spaceMemberDAO.getSpacesIdsByUserName(identity.getRemoteId(), offset, limit);

    List<String> ids = new LinkedList<>();
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (Long spaceId : spaceIds) {
        ids.add(String.valueOf(spaceId));
      }
    }
    return ids;
  }

  public List<String> getMemberRoleSpaceIds(String identityId, int offset, int limit) throws SpaceStorageException {
    Identity identity = identityStorage.findIdentityById(identityId);
    List<Long> spaceIds = spaceMemberDAO.getSpaceIdByMemberId(identity.getRemoteId(), offset, limit);

    List<String> ids = new LinkedList<>();
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (Long spaceId : spaceIds) {
        ids.add(String.valueOf(spaceId));
      }
    }
    return ids;
  }

  public List<String> getManagerRoleSpaceIds(String identityId,
                                             int offset,
                                             int limit) throws SpaceStorageException {
    Identity identity = identityStorage.findIdentityById(identityId);
    List<Long> spaceIds = spaceMemberDAO.getSpaceIdsByUserRole(identity.getRemoteId(),
                                                               SpaceMembershipStatus.MANAGER,
                                                               offset,
                                                               limit);

    List<String> ids = new LinkedList<>();
    if (spaceIds != null && !spaceIds.isEmpty()) {
      for (Long spaceId : spaceIds) {
        ids.add(String.valueOf(spaceId));
      }
    }
    return ids;
  }

  public List<Space> getMemberSpaces(String userId) throws SpaceStorageException {
    return getMemberSpaces(userId, 0, -1);
  }

  public List<Space> getMemberSpaces(String userId, long offset, long limit) throws SpaceStorageException {
    return getMemberSpacesByFilter(userId, null, offset, limit);
  }

  public List<Space> getMemberSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(userId, SpaceMembershipStatus.MEMBER, spaceFilter, offset, limit);
  }

  public List<Space> getFavoriteSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    SpaceFilter favoriteSpaceFilter = spaceFilter.clone();
    favoriteSpaceFilter.setFavorite(true);
    return getSpaces(userId, null, favoriteSpaceFilter, offset, limit);
  }

  public int getFavoriteSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    SpaceFilter favoriteSpaceFilter = spaceFilter.clone();
    favoriteSpaceFilter.setFavorite(true);
    return getSpacesCount(userId, null, favoriteSpaceFilter);
  }

  public int getMemberSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    return getSpacesCount(userId, SpaceMembershipStatus.MEMBER, spaceFilter);
  }

  public int getMemberSpacesCount(String userId) throws SpaceStorageException {
    return getMemberSpacesByFilterCount(userId, null);
  }

  public List<Space> getPendingSpaces(String userId) throws SpaceStorageException {
    return getPendingSpaces(userId, 0, -1);
  }

  public List<Space> getPendingSpaces(String userId, long offset, long limit) throws SpaceStorageException {
    return getPendingSpacesByFilter(userId, null, offset, limit);
  }

  public List<Space> getPendingSpacesByFilter(String userId, SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(userId, SpaceMembershipStatus.PENDING, spaceFilter, offset, limit);
  }

  public int getPendingSpacesByFilterCount(String userId, SpaceFilter spaceFilter) {
    return getSpacesCount(userId, SpaceMembershipStatus.PENDING, spaceFilter);
  }

  public int getPendingSpacesCount(String userId) throws SpaceStorageException {
    return getPendingSpacesByFilterCount(userId, null);
  }

  public Space getSpaceByGroupId(String groupId) throws SpaceStorageException {
    SpaceEntity entity = spaceDAO.getSpaceByGroupId(groupId);
    return fillSpaceFromEntity(entity);
  }

  public Space getSpaceById(long spaceId) throws SpaceStorageException {
    SpaceEntity entity = spaceDAO.find(spaceId);
    return fillSpaceFromEntity(entity);
  }

  public Space getSpaceByPrettyName(String spacePrettyName) throws SpaceStorageException {
    SpaceEntity entity = spaceDAO.getSpaceByPrettyName(spacePrettyName);
    return fillSpaceFromEntity(entity);
  }

  /**
   * @param text a text the display name must contain, ignoring case
   * @param limit the most group identifiers read, of the spaces in creation
   *          order
   * @return the group identifiers of the spaces whose display name contains
   *         the text, none for a blank text
   */
  public List<String> getSpaceGroupIdsByDisplayName(String text, int limit) {
    return spaceDAO.findGroupIdsByDisplayName(text, limit);
  }

  public List<Space> getSpaces(long offset, long limit) throws SpaceStorageException {
    return getSpacesByFilter(null, offset, limit);
  }

  public List<Space> getSpacesByFilter(SpaceFilter spaceFilter, long offset, long limit) {
    return getSpaces(null, null, spaceFilter, offset, limit);
  }

  public List<Space> getVisibleSpaces(String userId, SpaceFilter spaceFilter) throws SpaceStorageException {
    return getVisibleSpaces(userId, spaceFilter, 0, -1);
  }

  public List<Space> getVisibleSpaces(String userId,
                                      SpaceFilter spaceFilter,
                                      long offset,
                                      long limit) throws SpaceStorageException {
    XSpaceFilter xFilter = new XSpaceFilter();
    xFilter.setSpaceFilter(spaceFilter);
    xFilter.setRemoteId(userId);
    xFilter.setStatus(SpaceMembershipStatus.MEMBER);
    xFilter.setExtraStatus(SpaceMembershipStatus.INVITED);
    xFilter.setIncludePrivate(true);
    return getSpacesByFilter(xFilter, offset, limit);
  }

  public int getVisibleSpacesCount(String userId, SpaceFilter spaceFilter) throws SpaceStorageException {
    XSpaceFilter xFilter = new XSpaceFilter();
    xFilter.setSpaceFilter(spaceFilter);
    xFilter.setRemoteId(userId);
    xFilter.setStatus(SpaceMembershipStatus.MEMBER);
    xFilter.setIncludePrivate(true);
    return getSpacesCount(userId, null, xFilter);
  }

  public Instant getSpaceMembershipDate(long spaceId, String username) {
    return spaceMemberDAO.getSpaceMembershipDate(spaceId, username);
  }

  public void renameSpace(Space space) throws SpaceStorageException {
    SpaceEntity entity = spaceDAO.find(Long.parseLong(space.getId()));
    // Retrieve identity before saving
    Identity identitySpace = identityStorage.findIdentity(SpaceIdentityProvider.NAME, entity.getPrettyName());

    EntityConverterUtils.buildFrom(space, entity);
    entity.setUpdatedDate(new Date());
    spaceDAO.update(entity);

    // change profile of space
    if (identitySpace != null) {
      identitySpace.setRemoteId(space.getPrettyName());
      identityStorage.saveIdentity(identitySpace);

      Profile profileSpace = identitySpace.getProfile();
      profileSpace.setProperty(Profile.URL, space.getUrl());
      identityStorage.saveProfile(profileSpace);
    }
  }

  /**
   * Toggles the user's IGNORED row under the space's row lock, for a user who
   * isn't a member, a manager counting as one, and removes their INVITED and
   * PENDING rows.
   *
   * @param spaceId space technical identifier
   * @param userId user name
   */
  @ContainerTransactional(atomic = true)
  public void ignoreSpace(String spaceId, String userId) {
    long id = Long.parseLong(spaceId);
    // a manager counts as a member
    if (!spaceDAO.lockForUpdate(id) || getStoredStatuses(id, userId).contains(SpaceMembershipStatus.MEMBER)) {
      return;
    }
    SpaceEntity entity = spaceDAO.findForUpdate(id);
    removeMemberRow(entity, userId, SpaceMembershipStatus.INVITED);
    removeMemberRow(entity, userId, SpaceMembershipStatus.PENDING);
    if (!removeMemberRow(entity, userId, SpaceMembershipStatus.IGNORED)) {
      entity.getMembers().add(new SpaceMemberEntity(entity, userId, SpaceMembershipStatus.IGNORED, Instant.now()));
    }
    addManagersMemberRows(entity);
    spaceDAO.update(entity);
  }

  /**
   * Changes one user's member rows, under the space's row lock, deciding the
   * change's guard on the rows read under it. A change that adds and removes
   * nothing writes nothing. No other user's row is written, but the MEMBER row
   * a manager of the space lacks.
   *
   * @param spaceId space technical identifier
   * @param userId user name
   * @param change the change to apply
   * @return the statuses held, added and removed
   * @throws ObjectNotFoundException when the space has no row
   */
  @ContainerTransactional(atomic = true)
  public MembershipChangeResult changeMembership(long spaceId,
                                                 String userId,
                                                 MembershipChange change) throws ObjectNotFoundException {
    if (!spaceDAO.lockForUpdate(spaceId)) {
      throw new ObjectNotFoundException("Space with id " + spaceId + " doesn't exist");
    }
    Set<SpaceMembershipStatus> held = getStoredStatuses(spaceId, userId);
    MembershipChange appliedChange = change;
    while (appliedChange != null && !appliedChange.accepts(held)) {
      appliedChange = appliedChange.otherwise();
    }
    Set<SpaceMembershipStatus> added = EnumSet.noneOf(SpaceMembershipStatus.class);
    Set<SpaceMembershipStatus> removed = EnumSet.noneOf(SpaceMembershipStatus.class);
    if (appliedChange == null || appliedChange.changesNothing(held)) {
      return new MembershipChangeResult(held, added, removed);
    }
    SpaceEntity entity = spaceDAO.findForUpdate(spaceId);
    // a manager is a member: the rows say so before the change
    addManagersMemberRows(entity);
    for (SpaceMembershipStatus status : appliedChange.remove()) {
      if (removeMemberRow(entity, userId, status)) {
        removed.add(status);
      }
    }
    for (SpaceMembershipStatus status : appliedChange.add()) {
      if (!held.contains(status) || removed.contains(status)) {
        entity.getMembers().add(new SpaceMemberEntity(entity, userId, status, Instant.now()));
        added.add(status);
      }
    }
    addManagersMemberRows(entity);
    entity.setUpdatedDate(new Date());
    spaceDAO.update(entity);
    return new MembershipChangeResult(held, added, removed);
  }

  /**
   * The statuses of the user's rows as stored, a manager counting as a member.
   */
  private Set<SpaceMembershipStatus> getStoredStatuses(long spaceId, String userId) {
    Set<SpaceMembershipStatus> statuses = EnumSet.noneOf(SpaceMembershipStatus.class);
    statuses.addAll(spaceMemberDAO.getMemberStatuses(spaceId, userId));
    if (statuses.contains(SpaceMembershipStatus.MANAGER)) {
      statuses.add(SpaceMembershipStatus.MEMBER);
    }
    return statuses;
  }

  private boolean removeMemberRow(SpaceEntity entity, String userId, SpaceMembershipStatus status) {
    return entity.getMembers().removeIf(member -> member.getStatus() == status && StringUtils.equals(member.getUserId(), userId));
  }

  /**
   * A manager is a member: adds the MEMBER row a user holding a MANAGER row
   * lacks.
   */
  private void addManagersMemberRows(SpaceEntity entity) {
    Set<String> members = new HashSet<>();
    Set<String> managers = new HashSet<>();
    entity.getMembers().forEach(member -> {
      if (member.getStatus() == SpaceMembershipStatus.MEMBER) {
        members.add(member.getUserId());
      } else if (member.getStatus() == SpaceMembershipStatus.MANAGER) {
        managers.add(member.getUserId());
      }
    });
    managers.removeAll(members);
    managers.forEach(userId -> entity.getMembers()
                                     .add(new SpaceMemberEntity(entity, userId, SpaceMembershipStatus.MEMBER, Instant.now())));
  }

  public boolean isSpaceIgnored(String spaceId, String userId) {
    SpaceMemberEntity entity = spaceMemberDAO.getSpaceMemberShip(userId, Long.parseLong(spaceId), SpaceMembershipStatus.IGNORED);
    return entity != null;
  }

  @ExoTransactional
  public Space saveSpace(Space space, Long parentSpaceId, boolean isNew) throws SpaceStorageException {
    try {
      SpaceEntity entity = isNew ? new SpaceEntity() : spaceDAO.find(Long.parseLong(space.getId()));
      if (!isNew && entity == null) {
        throw new SpaceStorageException(SpaceStorageException.Type.FAILED_TO_SAVE_SPACE);
      }
      EntityConverterUtils.buildFrom(space, entity);
      if (parentSpaceId != null && parentSpaceId > 0) {
        SpaceEntity parent = spaceDAO.find(parentSpaceId);
        if (parent == null) {
          throw new SpaceStorageException(SpaceStorageException.Type.FAILED_TO_SAVE_SPACE,
                                          "Parent space not found: " + parentSpaceId);
        }
        entity.setParentSpaceId(parent.getId());
      } else {
        entity.setParentSpaceId(null);
      }
      entity.setUpdatedDate(new Date());
      entity = isNew ? spaceDAO.create(entity) : spaceDAO.update(entity);
      space.setId(String.valueOf(entity.getId()));

      return getSpaceById(entity.getId());
    } catch (NumberFormatException e) {
      throw new SpaceStorageException(SpaceStorageException.Type.FAILED_TO_SAVE_SPACE, "Invalid space ID", e);
    }
  }

  @ExoTransactional
  public Space saveSpace(Space space, boolean isNew) throws SpaceStorageException {
    return saveSpace(space, space.getParentSpaceId(), isNew);
  }

  @ExoTransactional
  public void updateSpaceAccessed(String remoteId, Space space) {
    SpaceMemberEntity member = spaceMemberDAO.getSpaceMemberShip(remoteId,
                                                                 Long.parseLong(space.getId()),
                                                                 SpaceMembershipStatus.MEMBER);
    if (member != null) {
      member.setVisited(true);
      member.setLastAccess(new Date());
    }
    spaceMemberDAO.update(member);
  }

  public List<Space> getPendingSpaceRequestsToManage(String username, int offset, int limit) {
    List<Tuple> spaceRequestsToManage = spaceMemberDAO.getPendingSpaceRequestsToManage(username, offset, limit);
    if (spaceRequestsToManage == null || spaceRequestsToManage.isEmpty()) {
      return Collections.emptyList();
    }
    List<Space> spaces = new ArrayList<>();
    for (Tuple tuple : spaceRequestsToManage) {
      Space space = new Space();
      space.setId(tuple.get(1).toString());
      space.setPendingUsers(new String[] { tuple.get(0).toString() });
      spaces.add(space);
    }
    return spaces;
  }

  public int countPendingSpaceRequestsToManage(String username) {
    return spaceMemberDAO.countPendingSpaceRequestsToManage(username);
  }

  public List<SpaceExternalInvitation> findSpaceExternalInvitationsBySpaceId(String spaceId) {
    return spaceExternalInvitationDAO.findSpaceExternalInvitationsBySpaceId(spaceId)
                                     .stream()
                                     .map(this::fillSpaceExternalInvitationFromEntity)
                                     .toList();
  }

  public void saveSpaceExternalInvitation(String spaceId, String email, String tokenId) {
    SpaceExternalInvitationEntity spaceExternalInvitation = new SpaceExternalInvitationEntity();
    spaceExternalInvitation.setSpaceId(spaceId);
    spaceExternalInvitation.setUserEmail(email);
    spaceExternalInvitation.setTokenId(tokenId);
    spaceExternalInvitation.setCreatedDate(Instant.now());
    spaceExternalInvitationDAO.create(spaceExternalInvitation);
  }

  public SpaceExternalInvitation findSpaceExternalInvitationById(String invitationId) {
    SpaceExternalInvitationEntity spaceExternalInvitationEntity = spaceExternalInvitationDAO.find(Long.parseLong(invitationId));
    return fillSpaceExternalInvitationFromEntity(spaceExternalInvitationEntity);
  }

  public void deleteSpaceExternalInvitation(SpaceExternalInvitation spaceExternalInvitation) {
    SpaceExternalInvitationEntity spaceExternalInvitationEntity =
                                                                spaceExternalInvitationDAO.find(spaceExternalInvitation.getInvitationId());
    spaceExternalInvitationDAO.delete(spaceExternalInvitationEntity);
  }

  public List<String> findExternalInvitationsSpacesByEmail(String email) {
    return spaceExternalInvitationDAO.findExternalInvitationsSpacesByEmail(email);
  }

  public void deleteExternalUserInvitations(String email) {
    spaceExternalInvitationDAO.deleteExternalUserInvitations(email);
  }

  public int countExternalMembers(Long spaceId) {
    return spaceMemberDAO.countExternalMembers(spaceId);
  }

  /**
   * Lists the spaces where a profile owner has the member role, restricted to
   * what a viewer is allowed to see. The access decision itself belongs to the
   * Service layer: this method only translates an already decided scope into a
   * datastore filter.
   *
   * @param viewerUsername remote id of the viewer, mandatory. When it is the
   *          profile owner themselves, both scopes list every space they are a
   *          member of, hidden ones included — the viewer is a member of all of
   *          them by definition
   * @param profileOwnerUsername remote id of the profile owner
   * @param scope effective {@link UserSpacesScope}, as decided by the Service
   * @param sorting the {@link Sorting} to apply
   * @param offset The starting point
   * @param limit The maximum number of returned results
   * @return {@link List} of {@link Space}
   * @throws IllegalArgumentException when the viewer or the profile owner is
   *           missing
   */
  public List<Space> getUserSpaces(String viewerUsername,
                                   String profileOwnerUsername,
                                   UserSpacesScope scope,
                                   Sorting sorting,
                                   long offset,
                                   long limit) {
    return getSpaces(profileOwnerUsername,
                     SpaceMembershipStatus.MEMBER,
                     buildUserSpacesFilter(viewerUsername, profileOwnerUsername, scope, sorting),
                     offset,
                     limit);
  }

  /**
   * Counts the spaces returned by
   * {@link #getUserSpaces(String, String, UserSpacesScope, Sorting, long, long)}.
   *
   * @param viewerUsername remote id of the viewer, mandatory
   * @param profileOwnerUsername remote id of the profile owner
   * @param scope effective {@link UserSpacesScope}, as decided by the Service
   * @return the number of spaces
   * @throws IllegalArgumentException when the viewer or the profile owner is
   *           missing
   */
  public int countUserSpaces(String viewerUsername, String profileOwnerUsername, UserSpacesScope scope) {
    return getSpacesCount(profileOwnerUsername,
                          SpaceMembershipStatus.MEMBER,
                          buildUserSpacesFilter(viewerUsername, profileOwnerUsername, scope, null));
  }

  /**
   * Refuses a profile spaces listing that carries no viewer. An absent viewer is
   * a caller error, not a licence to list the owner's hidden spaces, so it must
   * never degenerate into the unfiltered listing. Validated by the cached
   * storage before the cache is consulted, so the exception is not raised from
   * inside a cache loader — which would surface it wrapped.
   *
   * @param viewerUsername remote id of the viewer
   * @param profileOwnerUsername remote id of the profile owner
   * @throws IllegalArgumentException when either is missing
   */
  protected void validateUserSpacesArguments(String viewerUsername, String profileOwnerUsername) {
    if (StringUtils.isBlank(viewerUsername)) {
      throw new IllegalArgumentException("space.viewerIsMandatory");
    }
    if (StringUtils.isBlank(profileOwnerUsername)) {
      throw new IllegalArgumentException("space.profileOwnerIsMandatory");
    }
  }

  /**
   * Normalises the scope of a profile spaces listing: a missing scope is the
   * restrictive one. The effective scope is decided by the Service, and this
   * layer must never widen when it was not told which scope to apply. Both the
   * filter and the cached storage's key derive from this single method, so the
   * predicate and the cache key can never disagree on what a null scope means —
   * a disagreement there is an access-control defect, not a staleness one.
   *
   * @param scope the requested {@link UserSpacesScope}, possibly null
   * @return the scope to apply, never null
   */
  protected UserSpacesScope normalizeUserSpacesScope(UserSpacesScope scope) {
    return scope == null ? UserSpacesScope.COMMON : scope;
  }

  /**
   * Builds the filter of the profile spaces listing. The viewer axis is always
   * set, own profile included: with the viewer as the profile owner the axis
   * matches every space of the listing, so the result is the same as it would be
   * without it, and no scope is ever silently dropped here. Deciding the
   * effective scope stays the Service's job, in one place.
   */
  private XSpaceFilter buildUserSpacesFilter(String viewerUsername,
                                             String profileOwnerUsername,
                                             UserSpacesScope scope,
                                             Sorting sorting) {
    validateUserSpacesArguments(viewerUsername, profileOwnerUsername);
    XSpaceFilter filter = new XSpaceFilter();
    if (sorting != null) {
      filter.setSorting(sorting);
    }
    filter.setCommonWithUserId(viewerUsername);
    filter.setCommonWithUserScope(normalizeUserSpacesScope(scope));
    return filter;
  }

  public List<Space> getCommonSpaces(String userId, String otherUserId, int offset, int limit) {
    List<SpaceEntity> commonSpaces = spaceDAO.getCommonSpaces(userId, otherUserId, offset, limit);
    return commonSpaces.stream()
                       .map(this::fillSpaceFromEntity)
                       .toList();
  }

  public int countCommonSpaces(String userId, String otherUserId) {
    return spaceDAO.countCommonSpaces(userId, otherUserId);
  }

  public Map<Long, Long> countSpacesByTemplate() {
    return spaceDAO.countSpacesByTemplate();
  }

  public List<Long> getSpaceCategoryIds() {
    return spaceDAO.getSpaceCategoryIds();
  }

  /**
   * @param spaceId the space technical identifier
   * @return the usernames of the space members whose user is enabled, grouped by
   *         membership status, each array being distinct and in membership
   *         creation order. A status without any membership has no entry. The
   *         order doesn't apply to {@link Space#getMembers()}, which merges two
   *         of these arrays.
   */
  private Map<SpaceMembershipStatus, String[]> getSpaceMembersByStatus(long spaceId) {
    Map<SpaceMembershipStatus, Set<String>> usernamesByStatus = new EnumMap<>(SpaceMembershipStatus.class);
    Set<String> usernames = new LinkedHashSet<>();
    for (Tuple membership : spaceMemberDAO.getSpaceMemberships(spaceId)) {
      String username = membership.get(0, String.class);
      SpaceMembershipStatus membershipStatus = membership.get(1, SpaceMembershipStatus.class);
      if (StringUtils.isNotBlank(username) && !UNLISTED_STATUSES.contains(membershipStatus)) {
        usernamesByStatus.computeIfAbsent(membershipStatus, status -> new LinkedHashSet<>()).add(username);
        usernames.add(username);
      }
    }
    Set<String> enabledUsernames = getEnabledUsernames(new ArrayList<>(usernames));
    Map<SpaceMembershipStatus, String[]> members = new EnumMap<>(SpaceMembershipStatus.class);
    usernamesByStatus.forEach((status, statusUsernames) -> members.put(status,
                                                                       statusUsernames.stream()
                                                                                      .filter(enabledUsernames::contains)
                                                                                      .toArray(String[]::new)));
    return members;
  }

  /**
   * @param usernames usernames to check
   * @return the usernames of enabled users found among them. The database may
   *         compare names ignoring case, hence the caller only keeps the names
   *         found as is in the result.
   */
  private Set<String> getEnabledUsernames(List<String> usernames) {
    Set<String> enabledUsernames = new HashSet<>();
    for (int from = 0; from < usernames.size(); from += IN_CLAUSE_SIZE) {
      List<String> slice = usernames.subList(from, Math.min(from + IN_CLAUSE_SIZE, usernames.size()));
      enabledUsernames.addAll(identityDAO.findEnabledRemoteIds(OrganizationIdentityProvider.NAME, slice));
    }
    return enabledUsernames;
  }

  /**
   * Fills {@link Space}'s properties to {@link SpaceEntity}'s.
   *
   * @param entity the space entity
   */
  private Space fillSpaceFromEntity(SpaceEntity entity) {
    if (entity == null) {
      return null;
    }
    Space space = new Space();
    fillSpaceSimpleFromEntity(entity, space);

    Map<SpaceMembershipStatus, String[]> membersByStatus = getSpaceMembersByStatus(entity.getId());
    space.setPendingUsers(membersByStatus.getOrDefault(SpaceMembershipStatus.PENDING, new String[0]));
    space.setInvitedUsers(membersByStatus.getOrDefault(SpaceMembershipStatus.INVITED, new String[0]));

    //
    String[] members = membersByStatus.getOrDefault(SpaceMembershipStatus.MEMBER, new String[0]);
    String[] redactors = membersByStatus.getOrDefault(SpaceMembershipStatus.REDACTOR, new String[0]);
    String[] publishers = membersByStatus.getOrDefault(SpaceMembershipStatus.PUBLISHER, new String[0]);
    String[] managers = membersByStatus.getOrDefault(SpaceMembershipStatus.MANAGER, new String[0]);

    //
    Set<String> membersList = new HashSet<>();
    if (members != null)
      membersList.addAll(Arrays.asList(members));
    if (managers != null)
      membersList.addAll(Arrays.asList(managers));

    //
    space.setMembers(membersList.toArray(new String[] {}));
    space.setRedactors(redactors);
    space.setPublishers(publishers);
    space.setManagers(managers);
    space.setSovereign(entity.isSovereign());
    space.setLastUpdatedTime(entity.getUpdatedDate().getTime());
    space.setExtendedProperties(entity.getExtendedProperties());
    return space;
  }

  private List<Space> getSpaces(String userId,
                                SpaceMembershipStatus status,
                                SpaceFilter spaceFilter,
                                long offset,
                                long limit) {
    if (StringUtils.isBlank(userId)
        && (spaceFilter == null || StringUtils.isBlank(spaceFilter.getRemoteId()))
        && status != null) {
      if (LOG.isDebugEnabled()) {
        LOG.warn("Can't search for spaces with membership while user is null", new IllegalStateException());
      } else {
        LOG.warn("Can't search for spaces with membership while user is null. Enable debug level for full stack trace.");
      }
    }
    XSpaceFilter filter = new XSpaceFilter();
    filter.setSpaceFilter(spaceFilter);
    if (userId != null) {
      filter.setRemoteId(userId);
      if (status != null) {
        filter.setStatus(status);
      }
    }

    if (filter.isFavorite() && StringUtils.isNotBlank(filter.getRemoteId())) {
      addFavoriteSpaceIdsToFilter(filter);
      if (CollectionUtils.isEmpty(filter.getIds())) {
        return Collections.emptyList();
      }
    }

    List<Long> spaceIds = spaceDAO.getSpaceIdsByFilter(filter, offset, limit);
    return spaceIds.stream().map(this::getSpaceById).toList();
  }

  private int getSpacesCount(String userId,
                             SpaceMembershipStatus status,
                             SpaceFilter spaceFilter) {
    if (StringUtils.isBlank(userId) && status != null) {
      if (LOG.isDebugEnabled()) {
        LOG.warn("Can't search for spaces with membership while user is null", new IllegalStateException());
      } else {
        LOG.warn("Can't search for spaces with membership while user is null. Enable debug level for full stack trace.");
      }
    }
    XSpaceFilter filter = new XSpaceFilter();
    filter.setSpaceFilter(spaceFilter);
    if (userId != null) {
      filter.setRemoteId(userId);
      if (status != null) {
        filter.setStatus(status);
      }
    }

    if (filter.isFavorite() && StringUtils.isNotBlank(filter.getRemoteId())) {
      addFavoriteSpaceIdsToFilter(filter);
      if (CollectionUtils.isEmpty(filter.getIds())) {
        return 0;
      }
    }

    return spaceDAO.getSpacesCountByFilter(filter);
  }

  private void addFavoriteSpaceIdsToFilter(XSpaceFilter filter) {
    Identity identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, filter.getRemoteId());
    if (identity != null) {
      long userIdentityId = Long.parseLong(identity.getId());
      List<MetadataItem> metadataItems = favoriteService.getFavoriteItemsByCreatorAndType(SPACE_METADATA_OBJECT_TYPE,
                                                                                          userIdentityId,
                                                                                          0,
                                                                                          -1);
      Set<Long> favoriteSpaceIds = metadataItems.stream()
                                                .map(metadataItem -> Long.parseLong(metadataItem.getObjectId()))
                                                .collect(Collectors.toSet());
      filter.setIds(favoriteSpaceIds);
    }
  }

  private List<Space> buildList(List<Long> ids) {
    List<Space> spaces = new LinkedList<>();
    if (ids != null) {
      for (Long id : ids) {
        spaces.add(getSpaceById(id));
      }
    }
    return spaces;
  }

  /**
   * Fills {@link Space}'s properties to {@link SpaceEntity}'s.
   *
   * @param entity the space entity from RDBMS
   * @param space the space pojo for services
   */
  private Space fillSpaceSimpleFromEntity(SpaceEntity entity, Space space) {
    space.setId(String.valueOf(entity.getId()));
    space.setDisplayName(entity.getDisplayName());
    space.setPrettyName(entity.getPrettyName());
    if (entity.getRegistration() != null) {
      space.setRegistration(entity.getRegistration().name().toLowerCase());
    }
    space.setDescription(entity.getDescription());
    space.setTemplateId(entity.getTemplateId() == null ? 0 : entity.getTemplateId().longValue());
    if (entity.getVisibility() != null) {
      space.setVisibility(entity.getVisibility().name().toLowerCase());
    }
    space.setGroupId(entity.getGroupId());
    space.setPublicSiteId(entity.getPublicSiteId());
    space.setPublicSiteVisibility(entity.getPublicSiteVisibility() == null ? null :
                                                                           entity.getPublicSiteVisibility().name().toLowerCase());
    space.setUrl(entity.getUrl());
    space.setCreatedTime(entity.getCreatedDate().getTime());
    space.setLastUpdatedTime(entity.getUpdatedDate().getTime());
    space.setDeletePermissions(entity.getDeletePermissions());
    space.setLayoutPermissions(entity.getLayoutPermissions());
    space.setPublicSitePermissions(entity.getPublicSitePermissions());
    space.setCategoryIds(entity.getCategoryIds());
    space.setSovereign(entity.isSovereign());
    space.setParentSpaceId(entity.getParentSpaceId());
    space.setExtendedProperties(entity.getExtendedProperties());

    Date lastUpdated = ObjectUtils.getFirstNonNull(entity::getAvatarLastUpdated, () -> new Date(System.currentTimeMillis()));
    space.setAvatarLastUpdated(lastUpdated.getTime());
    space.setAvatarUrl(LinkProvider.buildAvatarURL(SpaceIdentityProvider.NAME,
                                                   space.getId(),
                                                   true,
                                                   lastUpdated.getTime()));
    lastUpdated = entity.getBannerLastUpdated();
    if (lastUpdated == null) {
      space.setBannerUrl(DEFAULT_BANNER_URL);
    } else {
      Long bannerLastUpdated = lastUpdated.getTime();
      space.setBannerLastUpdated(bannerLastUpdated);
      space.setBannerUrl(LinkProvider.buildBannerURL(SpaceIdentityProvider.NAME, space.getId(), true, bannerLastUpdated));
    }
    return space;
  }

  private SpaceExternalInvitation fillSpaceExternalInvitationFromEntity(SpaceExternalInvitationEntity spaceExternalInvitationEntity) {
    SpaceExternalInvitation spaceExternalInvitation = new SpaceExternalInvitation();
    spaceExternalInvitation.setInvitationId(spaceExternalInvitationEntity.getInvitationId());
    spaceExternalInvitation.setSpaceId(spaceExternalInvitationEntity.getSpaceId());
    spaceExternalInvitation.setUserEmail(spaceExternalInvitationEntity.getUserEmail());
    spaceExternalInvitation.setTokenId(spaceExternalInvitationEntity.getTokenId());

    Token token = remindPasswordTokenService.getToken(spaceExternalInvitationEntity.getTokenId(),
                                                      CookieTokenService.EXTERNAL_REGISTRATION_TOKEN);
    spaceExternalInvitation.setExpired(token == null || token.isExpired());

    Instant createdDate = ObjectUtils.getFirstNonNull(spaceExternalInvitationEntity::getCreatedDate,
                                                      () -> computeCreatedDate(token));
    if (createdDate != null) {
      spaceExternalInvitation.setCreatedDate(createdDate.toEpochMilli());
    }
    return spaceExternalInvitation;
  }

  public void setIdentityStorage(IdentityStorage identityStorage) {
    this.identityStorage = identityStorage;
  }

  private Instant computeCreatedDate(Token token) {
    return token == null ? null :
                         Instant.ofEpochMilli(token.getExpirationTimeMillis())
                                .minusSeconds(remindPasswordTokenService.getValidityTime());
  }

}
