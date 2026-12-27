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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.social.core.jpa.search.ExtendProfileFilter;
import org.exoplatform.social.core.jpa.storage.entity.ConnectionEntity;
import org.exoplatform.social.core.jpa.storage.entity.IdentityEntity;

public interface IdentityDAO extends GenericDAO<IdentityEntity, Long> {

  IdentityEntity findByProviderAndRemoteId(String providerId, String remoteId);

  long countIdentityByProvider(String providerId);

  /**
   * @param providerId the identity provider
   * @param remoteIds the remote ids to look for, at most 1000
   * @return the remote ids of the enabled identities of the provider matching
   *         one of the given remote ids, as compared by the database, which may
   *         ignore case. An empty list sends no query.
   */
  List<String> findEnabledRemoteIds(String providerId, List<String> remoteIds);

  /**
   * Reads identities with their properties and experiences, by two queries per
   * 1,000 identifiers, so that the reads by identifier made after them in the
   * same persistence context send none
   *
   * @param ids identity identifiers
   * @return the identities found, in no particular order
   */
  List<IdentityEntity> findIdentitiesWithProfileByIDs(List<Long> ids);

  ListAccess<IdentityEntity> findIdentities(ExtendProfileFilter filter);

  List<Long> getAllIds(int offset, int limit);  

  List<Long> getAllIdsByProvider(String providerId, int offset, int limit);

  /**
   * @return the non-deleted identity ids of a provider strictly greater than
   *         lastId, disabled ones included, in ascending id order — keyset
   *         iteration that never skips a row even when identities are
   *         soft-deleted while iterating
   */
  List<Long> getIdsByProviderAfterId(String providerId, long lastId, int limit);

  /**
   * @param providerId the identity provider
   * @param propertyName the name of a profile property
   * @param lastId the id after which the page starts, excluded
   * @param limit the page size, 0 or less for no limit
   * @return the non-deleted identity ids of the provider, disabled ones
   *         included, that hold a value for the property (a multi-valued
   *         property's values are one stored row), strictly greater than lastId,
   *         in ascending id order
   */
  List<Long> getIdsHoldingPropertyAfterId(String providerId, String propertyName, long lastId, int limit);

  /**
   * @param providerId the identity provider
   * @param lastId the id after which the page starts, excluded
   * @param limit the page size, 0 or less for no limit
   * @return the non-deleted disabled identity ids of the provider strictly
   *         greater than lastId, in ascending id order
   */
  List<Long> getDisabledIdsByProviderAfterId(String providerId, long lastId, int limit);

  /**
   * @param providerId the identity provider
   * @param internalsOnly whether the identities marked external are left out
   * @param afterRemoteId the remote id after which the list starts, excluded,
   *          or null to start from the first one
   * @param limit the maximum number of remote ids returned, 0 for all
   * @return the remote ids of the enabled, non-deleted identities of a
   *         provider, in ascending remote id order — keyset iteration over the
   *         provider's unique remote ids
   */
  List<String> getEnabledRemoteIdsAfter(String providerId, boolean internalsOnly, String afterRemoteId, int limit);

  ListAccess<Map.Entry<IdentityEntity, ConnectionEntity>> findAllIdentitiesWithConnections(long identityId,
                                                                                           String sortField,
                                                                                           String sortDirection);

  /**
   * set the DELETED flag to true
   * @param identityId the identity Id
   */
  void setAsDeleted(long identityId);

  /**
   * delete definitely an identity
   * @param identityId the identity Id
   */
  void hardDeleteIdentity(long identityId);

  /**
   * Get all identities by providerId sorted by sortField
   * 
   * @param providerId
   * @param sortField
   * @param sortDirection
   * @param enabled
   * @param userType
   * @param isConnected
   * @param enrollmentStatus
   * @param offset
   * @param limit
   * @return
   * @deprecated The old getAllIdsByProviderSorted method without remoteIds no longer exists, use getAllIdsByProviderSorted with the remoteIds parameter instead.
   */
  @Deprecated(forRemoval = true, since = "7.2.0")
  default List<String> getAllIdsByProviderSorted(String providerId, String sortField, String sortDirection, boolean enabled, String userType, Boolean isConnected, String enrollmentStatus, long offset, long limit) {
    return getAllIdsByProviderSorted(providerId, sortField, sortDirection, enabled, userType, isConnected, enrollmentStatus, null, offset, limit);
  }

  default List<String> getAllIdsByProviderSorted(String providerId, String sortField, String sortDirection, boolean enabled, String userType, Boolean isConnected, String enrollmentStatus, List<String> remoteIds, long offset, long limit) {
    return getAllIdsByProviderSorted(providerId, sortField, sortDirection, enabled, userType, isConnected, enrollmentStatus, remoteIds, null, null, offset, limit);
  }

  default List<String> getAllIdsByProviderSorted(String providerId, String sortField, String sortDirection, boolean enabled, String userType, Boolean isConnected, String enrollmentStatus, List<String> remoteIds, List<String> groupIds, String membershipType, long offset, long limit) {
    return getAllIdsByProviderSorted(providerId, sortField, sortDirection, enabled, userType, isConnected, enrollmentStatus, remoteIds, groupIds, membershipType, false, offset, limit);
  }

  default List<String> getAllIdsByProviderSorted(String providerId, String sortField, String sortDirection, boolean enabled, String userType, Boolean isConnected, String enrollmentStatus, List<String> remoteIds, List<String> groupIds, String membershipType, boolean includeInheritedMemberships, long offset, long limit) { // NOSONAR parameters count
    return Collections.emptyList();
  }

  /**
   * Get identity ids by providerId sorted by sortField
   * 
   * @param providerId
   * @param sortField
   * @param sortDirection
   * @param isEnabled
   * @param userType
   * @param isConnected
   * @param enrollmentStatus
   * @param offset
   * @param limit
   * @return
   *@deprecated The old getIdentityIdsByProviderSorted method without remoteIds no longer exists, use getIdentityIdsByProviderSorted with the remoteIds parameter instead.
   */
  @Deprecated(forRemoval = true, since = "7.2.0")
  default List<Long> getIdentityIdsByProviderSorted(String providerId,
                                                    String sortField,
                                                    String sortDirection,
                                                    boolean isEnabled,
                                                    String userType,
                                                    Boolean isConnected,
                                                    String enrollmentStatus,
                                                    long offset,
                                                    long limit) {
    return getIdentityIdsByProviderSorted(providerId, sortField, sortDirection, isEnabled, userType, isConnected, enrollmentStatus, null, offset, limit);
  }

  default List<Long> getIdentityIdsByProviderSorted(String providerId,
                                                    String sortField,
                                                    String sortDirection,
                                                    boolean isEnabled,
                                                    String userType,
                                                    Boolean isConnected,
                                                    String enrollmentStatus,
                                                    List<String> remoteIds,
                                                    long offset,
                                                    long limit) {
    return getIdentityIdsByProviderSorted(providerId, sortField, sortDirection, isEnabled, userType, isConnected, enrollmentStatus, remoteIds, null, null, offset, limit);
  }

  default List<Long> getIdentityIdsByProviderSorted(String providerId,
                                                    String sortField,
                                                    String sortDirection,
                                                    boolean isEnabled,
                                                    String userType,
                                                    Boolean isConnected,
                                                    String enrollmentStatus,
                                                    List<String> remoteIds,
                                                    List<String> groupIds,
                                                    String membershipType,
                                                    long offset,
                                                    long limit) {
    return getIdentityIdsByProviderSorted(providerId, sortField, sortDirection, isEnabled, userType, isConnected, enrollmentStatus, remoteIds, groupIds, membershipType, false, offset, limit);
  }

  default List<Long> getIdentityIdsByProviderSorted(String providerId,
                                                    String sortField,
                                                    String sortDirection,
                                                    boolean isEnabled,
                                                    String userType,
                                                    Boolean isConnected,
                                                    String enrollmentStatus,
                                                    List<String> remoteIds,
                                                    List<String> groupIds,
                                                    String membershipType,
                                                    boolean includeInheritedMemberships,
                                                    long offset,
                                                    long limit) { // NOSONAR parameters count
    List<String> foundRemoteIds = getAllIdsByProviderSorted(providerId, sortField, sortDirection, isEnabled, userType, isConnected, enrollmentStatus, remoteIds, groupIds, membershipType, includeInheritedMemberships, offset, limit);
    return foundRemoteIds == null ? Collections.emptyList() :
            foundRemoteIds.stream()
                    .map(remoteId -> findIdByProviderAndRemoteId(providerId, remoteId))
                    .filter(Objects::nonNull)
                    .toList();
  }

  /**
   * Counts the enabled users of several groups with one query, the members of
   * their nested groups included
   *
   * @param groupIds ids of the groups
   * @return the number of users of each group, a group without any user being
   *         absent
   */
  Map<String, Long> countUsersByGroupIds(List<String> groupIds);

  /**
   * Count identities by providerId
   *
   * @param providerId
   * @param userType
   * @param isConnected
   * @param enabled
   * @return
   *@deprecated The old getAllIdsCountByProvider method without remoteIds no longer exists, use getAllIdsCountByProvider with the remoteIds parameter instead.
   */
  @Deprecated(forRemoval = true, since = "7.2.0")
  default int getAllIdsCountByProvider(String providerId, String userType, Boolean isConnected, boolean enabled, String enrollmentStatus) {
    return getAllIdsCountByProvider(providerId, userType, isConnected, enabled, enrollmentStatus, null);
  }

  default int getAllIdsCountByProvider(String providerId, String userType, Boolean isConnected, boolean enabled, String enrollmentStatus, List<String> remoteIds) {
    return getAllIdsCountByProvider(providerId, userType, isConnected, enabled, enrollmentStatus, remoteIds, null, null);
  }

  default int getAllIdsCountByProvider(String providerId, String userType, Boolean isConnected, boolean enabled, String enrollmentStatus, List<String> remoteIds, List<String> groupIds, String membershipType) {
    return getAllIdsCountByProvider(providerId, userType, isConnected, enabled, enrollmentStatus, remoteIds, groupIds, membershipType, false);
  }
  
  default int getAllIdsCountByProvider(String providerId, String userType, Boolean isConnected, boolean enabled, String enrollmentStatus, List<String> remoteIds, List<String> groupIds, String membershipType, boolean includeInheritedMemberships) { // NOSONAR parameters count
    return 0;
  }

  default Long findIdByProviderAndRemoteId(String providerId, String remoteId) {
    IdentityEntity identity = findByProviderAndRemoteId(providerId, remoteId);
    return identity == null ? null : identity.getId();
  }

}
