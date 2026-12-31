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

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import io.meeds.common.persistence.PortableSequence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

@Entity(name = "SocIdentityEntity")
@Table(name = "SOC_IDENTITIES")
@NamedQueries({
        @NamedQuery(
                name = "SocIdentity.findIdentitiesByIDs",
                query = "SELECT identity " +
                  " FROM SocIdentityEntity identity "  +
                  " WHERE identity.id in (:ids) "
        ),
        @NamedQuery(
                name = "SocIdentity.findWithPropertiesByIDs",
                query = "SELECT identity FROM SocIdentityEntity identity LEFT JOIN FETCH identity.properties WHERE identity.id IN :ids"
        ),
        @NamedQuery(
                name = "SocIdentity.findWithExperiencesByIDs",
                query = "SELECT identity FROM SocIdentityEntity identity LEFT JOIN FETCH identity.experiences WHERE identity.id IN :ids"
        ),
        @NamedQuery(
                name = "SocIdentity.countIdentitiesByProviderWithExcludedIdentity",
                query = "SELECT count(identity) " +
                " FROM SocIdentityEntity identity "  +
                " WHERE   identity.deleted = FALSE " +
                "     AND identity.enabled = TRUE " +
                "     AND identity.providerId = :providerId "
          ),
        @NamedQuery(
                name = "SocIdentity.findByProviderAndRemoteId",
                query = "SELECT id FROM SocIdentityEntity id WHERE id.providerId = :providerId AND id.remoteId = :remoteId"
        ),
        @NamedQuery(
                name = "SocIdentity.findEnabledRemoteIds",
                query = "SELECT i.remoteId FROM SocIdentityEntity i WHERE i.providerId = :providerId AND i.remoteId IN :remoteIds AND i.enabled = TRUE"
        ),
        @NamedQuery(
                name = "SocIdentity.findIdByProviderAndRemoteId",
                query = "SELECT identity.id FROM SocIdentityEntity identity WHERE identity.providerId = :providerId AND identity.remoteId = :remoteId"
        ),
        @NamedQuery(
                name = "SocIdentity.countIdentityByProvider",
                query = "SELECT count(id) FROM SocIdentityEntity id WHERE id.deleted = FALSE AND id.enabled = TRUE AND id.providerId = :providerId"
        ),
        @NamedQuery(
                name = "SocIdentity.getAllIds",
                query = "SELECT i.id FROM SocIdentityEntity i WHERE i.deleted = FALSE AND i.enabled = TRUE"
        ),
        @NamedQuery(
                name = "SocIdentity.getAllIdsByProvider",
                query = "SELECT i.id FROM SocIdentityEntity i WHERE i.deleted = FALSE AND i.enabled = TRUE AND i.providerId = :providerId"
        ),
        @NamedQuery(
                name = "SocIdentity.getIdsByProviderAfterId",
                query = "SELECT i.id FROM SocIdentityEntity i WHERE i.deleted = FALSE AND i.providerId = :providerId AND i.id > :lastId ORDER BY i.id ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getDisabledIdsByProviderAfterId",
                query = "SELECT i.id FROM SocIdentityEntity i WHERE i.deleted = FALSE AND i.enabled = FALSE AND i.providerId = :providerId AND i.id > :lastId ORDER BY i.id ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getIdsHoldingPropertyAfterId",
                query = "SELECT i.id FROM SocIdentityEntity i JOIN i.properties p WHERE i.deleted = FALSE AND i.providerId = :providerId AND KEY(p) = :propertyName AND i.id > :lastId ORDER BY i.id ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getEnabledRemoteIds",
                query = "SELECT i.remoteId FROM SocIdentityEntity i WHERE i.providerId = :providerId AND i.enabled = TRUE AND i.deleted = FALSE ORDER BY i.remoteId ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getEnabledRemoteIdsAfter",
                query = "SELECT i.remoteId FROM SocIdentityEntity i WHERE i.providerId = :providerId AND i.enabled = TRUE AND i.deleted = FALSE AND i.remoteId > :afterRemoteId ORDER BY i.remoteId ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getEnabledInternalRemoteIds",
                query = "SELECT i.remoteId FROM SocIdentityEntity i WHERE i.providerId = :providerId AND i.enabled = TRUE AND i.deleted = FALSE AND NOT EXISTS (SELECT e.id FROM SocIdentityEntity e JOIN e.properties p WHERE e.id = i.id AND KEY(p) = 'external' AND VALUE(p) = 'true') ORDER BY i.remoteId ASC"
        ),
        @NamedQuery(
                name = "SocIdentity.getEnabledInternalRemoteIdsAfter",
                query = "SELECT i.remoteId FROM SocIdentityEntity i WHERE i.providerId = :providerId AND i.enabled = TRUE AND i.deleted = FALSE AND i.remoteId > :afterRemoteId AND NOT EXISTS (SELECT e.id FROM SocIdentityEntity e JOIN e.properties p WHERE e.id = i.id AND KEY(p) = 'external' AND VALUE(p) = 'true') ORDER BY i.remoteId ASC"
        )
})
public class IdentityEntity {

  @Id
  @PortableSequence(name = "SEQ_SOC_IDENTITY_ID")
  @Column(name="IDENTITY_ID")
  private long id;

  @Column(name = "PROVIDER_ID", nullable = false)
  private String providerId;

  @Column(name = "REMOTE_ID", nullable = false)
  private String remoteId;

  @Column(name = "ENABLED", nullable = false)
  private boolean enabled = true;

  @Column(name = "DELETED", nullable = false)
  private boolean deleted = false;

  @Column(name = "AVATAR_FILE_ID")
  private Long avatarFileId;

  @Column(name = "BANNER_FILE_ID")
  private Long bannerFileId;

  @ElementCollection(fetch = FetchType.EAGER)
  @MapKeyColumn(name = "NAME")
  @Column(name = "VALUE")
  @CollectionTable(name = "SOC_IDENTITY_PROPERTIES", joinColumns = {@JoinColumn(name = "IDENTITY_ID")})
  private Map<String, String> properties = new HashMap<String, String>();

  @OneToMany(mappedBy = "identity", fetch = FetchType.LAZY, cascade = {CascadeType.ALL}, orphanRemoval = true)
  private Set<ProfileExperienceEntity> experiences = new HashSet<>();

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "CREATED_DATE")
  private Date createdDate = new Date();

  @OneToMany(mappedBy = "receiver", fetch = FetchType.LAZY, cascade = {CascadeType.REMOVE}, orphanRemoval = true)
  private Set<ConnectionEntity> incomingConnections;

  @OneToMany(mappedBy = "sender", fetch = FetchType.LAZY, cascade = {CascadeType.REMOVE}, orphanRemoval = true)
  private Set<ConnectionEntity> outgoingConnections;

  public long getId() {
    return id;
  }

  public String getStringId() {
    return String.valueOf(id);
  }

  public void setId(long id) {
    this.id = id;
  }

  public String getProviderId() {
    return providerId;
  }

  public void setProviderId(String providerId) {
    this.providerId = providerId;
  }

  public String getRemoteId() {
    return remoteId;
  }

  public void setRemoteId(String remoteId) {
    this.remoteId = remoteId;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public boolean isDeleted() {
    return deleted;
  }

  public void setDeleted(boolean deleted) {
    this.deleted = deleted;
  }

  public Long getAvatarFileId() {
    return avatarFileId;
  }

  public void setAvatarFileId(Long avatarFileId) {
    this.avatarFileId = avatarFileId;
  }

  public Long getBannerFileId() {
    return bannerFileId;
  }

  public void setBannerFileId(Long bannerFileId) {
    this.bannerFileId = bannerFileId;
  }

  public Map<String, String> getProperties() {
    return properties;
  }

  public void setProperties(Map<String, String> properties) {
    this.properties = properties;
  }

  public Set<ProfileExperienceEntity> getExperiences() {
    return experiences;
  }

  public void setExperiences(Set<ProfileExperienceEntity> experiences) {
    this.experiences = experiences;
  }

  public Date getCreatedDate() {
    return createdDate;
  }

  public void setCreatedDate(Date createdTime) {
    this.createdDate = createdTime;
  }


}
