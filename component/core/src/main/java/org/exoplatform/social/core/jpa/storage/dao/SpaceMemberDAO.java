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
import java.util.List;

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceMemberEntity;
import org.exoplatform.social.core.search.Sorting;
import org.exoplatform.social.core.space.model.Space;

import io.meeds.social.space.constant.SpaceMembershipStatus;

import jakarta.persistence.Tuple;

public interface SpaceMemberDAO extends GenericDAO<SpaceMemberEntity, Long> {
    void deleteBySpace(SpaceEntity entity);

    /**
     * @param spaceId the space technical identifier
     * @return one {@link Tuple} of username and
     *         {@link SpaceMembershipStatus} per membership of the space, in
     *         creation order, whatever the state of the user
     */
    List<Tuple> getSpaceMemberships(Long spaceId);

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
   * Retrieves a page of the users of a space: the enabled users holding the
   * given membership status or, without a status, the disabled users holding any
   * membership
   *
   * @param spaceId space technical identifier
   * @param status membership status, {@code null} for the disabled users
   * @param excludedUsernames usernames left out
   * @param usernames usernames the list is restricted to, unless empty
   * @param sorting profile property the users are sorted on, those without it
   *          being left out, users of the same value being then sorted on their
   *          identity identifier. {@code null} to list the users in no order,
   *          whatever their properties
   * @param offset first user of the page
   * @param limit maximum number of users of the page
   * @return the identity identifiers of the users
   */
  List<Long> getSpaceMemberIdentityIds(Long spaceId,
                                       SpaceMembershipStatus status,
                                       List<String> excludedUsernames,
                                       List<String> usernames,
                                       Sorting sorting,
                                       int offset,
                                       int limit);

  /**
   * Tells whether a membership of a space matches, the identities of the users
   * not being read
   *
   * @param spaceId space technical identifier
   * @param status membership status
   * @param excludedUsernames usernames left out
   * @param usernames usernames the search is restricted to, unless empty
   * @return true when a user holds this status in the space
   */
  boolean hasSpaceMembership(Long spaceId,
                             SpaceMembershipStatus status,
                             List<String> excludedUsernames,
                             List<String> usernames);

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
     * Retrieves the Space Membership date
     * 
     * @param spaceId {@link Space} technical id
     * @param username User name (identifier)
     * @return {@link Instant} corresponding to the creation date of the
     *         membership
     */
    default Instant getSpaceMembershipDate(long spaceId, String username) {
      throw new UnsupportedOperationException();
    }

}
