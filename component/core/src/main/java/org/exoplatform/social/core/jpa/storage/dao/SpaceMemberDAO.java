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
package org.exoplatform.social.core.jpa.storage.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceMemberEntity;
import org.exoplatform.social.core.space.model.Space;

import io.meeds.social.space.constant.SpaceMembershipStatus;

import jakarta.persistence.Tuple;

public interface SpaceMemberDAO extends GenericDAO<SpaceMemberEntity, Long> {
    void deleteBySpace(SpaceEntity entity);

    SpaceMemberEntity getSpaceMemberShip(String remoteId, Long spaceId, SpaceMembershipStatus status);

    /**
     * Get space identity ids switch user status
     *
     * @param remoteId user {@link Identity} remote Id
     * @param status equals to MEMBER, MANAGER, PENDING, INVITED or IGNORED
     * @param offset The starting point
     * @param limit limit of results to retrieve
     * @return {@link List} of {@link Space} technical identifiers of type
     *         {@link Long}
     */
    default List<Long> getSpaceIdentityIdsByUserRole(String remoteId, SpaceMembershipStatus status, int offset, int limit) {
      throw new UnsupportedOperationException();
    }
    
    List<Long> getSpacesIdsByUserName(String userId, int offset, int limit);

    /**
     * Get space members switch status
     * 
     * @param spaceId
     * @param status equals to MEMBER, MANAGER, PENDING, INVITED or IGNORED
     * @param offset
     * @param limit
     * @return
     */
    List<String> getSpaceMembers(Long spaceId, SpaceMembershipStatus status, int offset, int limit);

    /**
     * Get disabled space members
     *
     * @param spaceId the space ID
     * @param offset offset of the page
     * @param limit number of elements on each page
     * @return list of user names
     */
    default List<String> getDisabledSpaceMembers(Long spaceId, int offset, int limit){
      throw new UnsupportedOperationException();
    }

    /**
     * Retrieves the list of {@link Space} technical identifiers
     * 
     * @param username user remote id
     * @param offset The starting point
     * @param limit The limitation of returned results
     * @return {@link List} of {@link Space} technical identifiers of type {@link Long}
     */
    default List<Long> getSpaceIdByMemberId(String username, int offset, int limit) {
      throw new UnsupportedOperationException();
    }

    /**
     * Retrieves the list of {@link Space} technical identifiers switch status
     *
     * @param username user remote id
     * @param status equals to MEMBER, MANAGER, PENDING, INVITED or IGNORED
     * @param offset The starting point
     * @param limit The limitation of returned results
     * @return {@link List} of {@link Space} technical identifiers of type {@link Long}
     */
    default List<Long> getSpaceIdsByUserRole(String username, SpaceMembershipStatus status, int offset, int limit) {
        throw new UnsupportedOperationException();
    }

  /**
   * Sort user identity remote ids
   * 
   * @param userNames
   * @param sortField
   * @param sortDirection
   * @param filterDisabled
   * @return {@link List} of userNames sorted by sortField
   */
  List<String> sortSpaceMembers(List<String> userNames,
                                String sortField,
                                String sortDirection,
                                boolean filterDisabled);

    /**
     * Count space members switch status
     * 
     * @param spaceId
     * @param status equals to MEMBER, MANAGER, PENDING, INVITED or IGNORED
     * @return
     */
    int countSpaceMembers(Long spaceId, SpaceMembershipStatus status);

    /**
     * Count disabled space members
     *
     * @param spaceId the spaceID
     * @return the number of disabled space members
     */
    default int countDisabledSpaceMembers(Long spaceId) {
      throw new UnsupportedOperationException();
    }

    /**
     * @param username username used to retrieve user spaces
     * @return the count of users requested to join spaces that user manages
     */
    int countPendingSpaceRequestsToManage(String username);

    /**
     * @param username username used to retrieve user spaces
     * @param offset offset of the query
     * @param limit limit of the query
     * @return {@link List} {@link Tuple} of users requested to
     *         join spaces that designated user (with userId parameter)
     *         manages
     */
    List<Tuple> getPendingSpaceRequestsToManage(String username, int offset, int limit);

    /**
     * Counts the number of external users in a specific space
     *
     * @param spaceId
     * @return counts the external members in the space
     */
    default int countExternalMembers(Long spaceId) {
        throw new UnsupportedOperationException();
    }

    /**
     * Retrieves the date the user joined the space as a member: the date of the
     * user's MEMBER membership, never the date of a later role (manager,
     * redactor, publisher) nor of a pending or ignored request
     * 
     * @param spaceId {@link Space} technical id
     * @param username User name (identifier)
     * @return {@link Instant} the user joined the space as a member, or null
     *         when the user is not a member
     */
    default Instant getSpaceMembershipDate(long spaceId, String username) {
      throw new UnsupportedOperationException();
    }

    /**
     * Retrieves the date of the user's membership of the given status
     * 
     * @param spaceId {@link Space} technical id
     * @param username User name (identifier)
     * @param status the membership status whose date is read
     * @return {@link Instant} the membership of that status was created, or
     *         null when the user has none
     */
    default Instant getSpaceMembershipDate(long spaceId, String username, SpaceMembershipStatus status) {
      throw new UnsupportedOperationException();
    }

  /**
   * @param spaceId space technical identifier
   * @param userId user name
   * @return every status the user holds in the space, one per row
   */
  List<SpaceMembershipStatus> getMemberStatuses(long spaceId, String userId);

  /**
   * @param spaceId space technical identifier
   * @param userIds user names to look for
   * @param statuses statuses one of which a user must hold
   * @return the given users who are enabled and hold one of the statuses
   */
  List<String> getMembersAmong(long spaceId, Collection<String> userIds, Collection<SpaceMembershipStatus> statuses);

    /**
     * Retrieves the enabled members who joined the space as members on or
     * after a date, the most recent first: the date of each one's MEMBER
     * membership, never of a later role nor of a pending or ignored request
     *
     * @param spaceId {@link Space} technical id
     * @param since the earliest join date kept
     * @param offset the index of the first member returned, 0 or less for the first
     * @param limit the most members returned, 0 or less for every member
     * @return each member's user name and join date, in that order
     */
    default Map<String, Instant> getSpaceMembersJoinedSince(long spaceId, Instant since, int offset, int limit) {
      throw new UnsupportedOperationException();
    }

}
