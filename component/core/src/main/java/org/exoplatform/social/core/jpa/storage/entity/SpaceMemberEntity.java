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
package org.exoplatform.social.core.jpa.storage.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Date;

import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;

import io.meeds.common.persistence.PortableSequence;
import io.meeds.social.space.constant.SpaceMembershipStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity(name = "SocSpaceMember")
@Table(name = "SOC_SPACES_MEMBERS")
@NamedQuery(
            name = "SpaceMember.getSpaceMembershipDate",
            query = """
                    SELECT mem.createdDate FROM SocSpaceMember mem
                    WHERE mem.space.id = :spaceId
                    AND mem.userId = :userId
                    AND mem.status = :status
                """)
@NamedQuery(name = "SpaceMember.getStatusesBySpaceAndUser",
            query = "SELECT mem.status FROM SocSpaceMember mem WHERE mem.space.id = :spaceId AND mem.userId = :userId")
@NamedQuery(name = "SpaceMember.getMembersAmong",
            query = """
                SELECT DISTINCT mem.userId FROM SocSpaceMember mem
                INNER JOIN SocIdentityEntity identity ON mem.userId = identity.remoteId
                WHERE mem.space.id = :spaceId
                AND mem.status IN :statuses
                AND identity.providerId = 'organization'
                AND identity.enabled = true
                AND identity.deleted = false
                AND mem.userId IN :userIds
                """)
@NamedQuery(
            name = "SpaceMember.getSpaceMembersJoinedSince",
            query = "SELECT spaceMember.userId, spaceMember.createdDate FROM SocSpaceMember AS spaceMember"
                + " INNER JOIN SocIdentityEntity AS identity ON spaceMember.userId = identity.remoteId"
                + " WHERE spaceMember.space.id = :spaceId"
                + " AND spaceMember.status = :status"
                + " AND spaceMember.createdDate >= :since"
                + " AND identity.providerId = '" + OrganizationIdentityProvider.NAME + "'"
                + " AND identity.enabled = true"
                + " ORDER BY spaceMember.createdDate DESC, spaceMember.userId ASC")
@NamedQuery(name = "SpaceMember.deleteBySpace", query = "DELETE FROM SocSpaceMember mem WHERE mem.space.id = :spaceId")
@NamedQuery(name = "SpaceMember.getSpaceIdentitiesIdByMemberId",
        query = "SELECT DISTINCT identity.id FROM SocIdentityEntity AS identity WHERE "
                + " identity.providerId = '" + SpaceIdentityProvider.NAME + "' AND "
                + " identity.remoteId IN "
                + "   (SELECT DISTINCT spaceMember.space.prettyName FROM SocSpaceMember AS spaceMember where "
                + "     spaceMember.userId = :userId AND "
                + "     spaceMember.status = :status "
                + "   ) ")
@NamedQuery(
    name = "SpaceMember.getSpaceIdByMemberId",
    query = "SELECT DISTINCT spaceMember.space.id FROM SocSpaceMember AS spaceMember"
        + "  WHERE spaceMember.userId = :userId "
        + "  AND spaceMember.status = :status "
        + "  ORDER BY spaceMember.space.id DESC"
)
@NamedQuery(name = "SpaceMember.getSpaceMembersByStatus",
        query = "SELECT DISTINCT spaceMember.userId FROM SocSpaceMember AS spaceMember "
                + " INNER JOIN SocIdentityEntity AS identity ON spaceMember.userId = identity.remoteId"
                + " WHERE spaceMember.status = :status "
                + " AND identity.enabled = true"
                + " AND   spaceMember.space.id = :spaceId ")
@NamedQuery(name = "SpaceMember.countSpaceMembersByStatus",
        query = "SELECT count(DISTINCT spaceMember.userId) FROM SocSpaceMember AS spaceMember"
                + " INNER JOIN SocIdentityEntity AS identity ON spaceMember.userId = identity.remoteId"
                + " WHERE spaceMember.status = :status "
                + " AND identity.enabled = true"
                + " AND   spaceMember.space.id = :spaceId ")
@NamedQuery(name = "SpaceMember.getMember", query = "SELECT mem FROM SocSpaceMember mem WHERE mem.userId = :userId AND mem.space.id = :spaceId AND mem.status = :status")
@NamedQuery(name = "SpaceMember.deleteByUsername", query = "DELETE FROM SocSpaceMember sm WHERE sm.userId = :username")
@NamedQuery(name = "SpaceMember.getSpaceMemberShip", query = "SELECT mem FROM SocSpaceMember mem WHERE mem.userId = :userId AND mem.space.id = :spaceId")
@NamedQuery(name = "SpaceMember.countPendingSpaceRequestsToManage", query = "SELECT count(*) FROM SocSpaceMember mem WHERE mem.status = :status AND mem.space.id in (SELECT mem_tmp.space.id FROM SocSpaceMember mem_tmp WHERE mem_tmp.userId = :userId AND mem_tmp.status = :user_status)")
@NamedQuery(name = "SpaceMember.getPendingSpaceRequestsToManage", query = "SELECT mem.userId, mem.space.id FROM SocSpaceMember mem WHERE mem.status = :status AND mem.space.id in (SELECT mem_tmp.space.id FROM SocSpaceMember mem_tmp WHERE mem_tmp.userId = :userId AND mem_tmp.status = :user_status) ORDER BY mem.space.id ASC, mem.id ASC")
@NamedQuery(name = "SpaceMember.getDisabledSpaceMembers",
        query = "SELECT spaceMember.userId FROM SocSpaceMember AS spaceMember INNER JOIN SocIdentityEntity AS identity ON spaceMember.userId = identity.remoteId WHERE identity.enabled = false  AND spaceMember.space.id = :spaceId\n" +
                " AND identity.providerId = '" + OrganizationIdentityProvider.NAME +"'")
@NamedQuery(name = "SpaceMember.countDisabledSpaceMembers",
        query = "SELECT count(*) FROM SocSpaceMember AS spaceMember INNER JOIN SocIdentityEntity AS identity ON spaceMember.userId = identity.remoteId WHERE identity.enabled = false  AND spaceMember.space.id = :spaceId\n" +
                " AND identity.providerId = '" + OrganizationIdentityProvider.NAME +"'")
@AllArgsConstructor
@NoArgsConstructor
public class SpaceMemberEntity implements Serializable {

  private static final long serialVersionUID = 1015703779692801839L;

  @Id
  @PortableSequence(name = "SEQ_SOC_SPACE_MEMBER_ID")
  @Column(name = "SPACE_MEMBER_ID")
  private Long              id;

  @ManyToOne
  @JoinColumn(name = "SPACE_ID", nullable = false)
  private SpaceEntity       space;

  @Column(name = "USER_ID", nullable = false)
  private String            userId;

  @Column(name = "STATUS", nullable = false)
  private SpaceMembershipStatus            status;

  /**
   * We can not set default lastAccess is Date(0L)
   * because some rdbms does not allow to store date as '1970-01-01 01:00:00 UTC' (e.g MySQL)
   * We can not set default value is null because the sort with null value is different between rdbms
   * and we can not control it in JPA Query
   *
   * Use the default date is '1970-01-02 01:00:00 UTC' is valid for both rdbms and requirement
   */
  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "LAST_ACCESS")
  private Date              lastAccess = new Date(86400000L);

  @Column(name = "VISITED")
  private boolean           visited;

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "CREATED_DATE")
  @Getter
  @Setter
  private Instant               createdDate;

  public SpaceMemberEntity(SpaceEntity space, String userId, SpaceMembershipStatus status, Instant createdDate) {
    this.setSpace(space);
    this.setUserId(userId);
    this.setStatus(status);
    this.setCreatedDate(createdDate);
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public SpaceEntity getSpace() {
    return space;
  }

  public void setSpace(SpaceEntity space) {
    this.space = space;
  }

  public String getUserId() {
    return userId;
  }

  public void setUserId(String userId) {
    this.userId = userId;
  }

  public SpaceMembershipStatus getStatus() {
    return status;
  }

  public void setStatus(SpaceMembershipStatus status) {
    this.status = status;
  }

  public Date getLastAccess() {
    return lastAccess;
  }

  public void setLastAccess(Date lastAccess) {
    this.lastAccess = lastAccess;
  }

  public boolean isVisited() {
    return visited;
  }

  public void setVisited(boolean visited) {
    this.visited = visited;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;

    SpaceMemberEntity that = (SpaceMemberEntity) o;

    if (!space.equals(that.space)) return false;
    if (!userId.equals(that.userId)) return false;
    return status == that.status;

  }

  @Override
  public int hashCode() {
    int result = space.hashCode();
    result = 31 * result + userId.hashCode();
    result = 31 * result + status.hashCode();
    return result;
  }

}
