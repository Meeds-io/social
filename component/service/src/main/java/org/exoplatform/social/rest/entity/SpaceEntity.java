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
package org.exoplatform.social.rest.entity;

import java.util.List;
import java.util.Map;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.social.core.identity.model.Identity;

import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
public class SpaceEntity extends BaseEntity {
  private static final long serialVersionUID = -5407676622915680099L;

  /**
   * The property holding what matched in the space's form values: a
   * {@code DataEntity} ({@code icon}, {@code tooltip}, {@code items[].label},
   * {@code items[].valueHtml}, {@code more}, {@code moreLabel}) that
   * {@code SpaceRest} builds from the match line the listing collected, on the
   * spaces a listing asked with {@code fieldMatches=true} returns.
   */
  public static final String FIELD_MATCHES    = "fieldMatches";

  public SpaceEntity() {
  }

  public SpaceEntity(String id) {
    super(id);
  }

  public SpaceEntity setIdentity(LinkEntity identity) {
    setProperty("identity", identity.getData());
    return this;
  }

  public SpaceEntity setIdentityId(String identityId) {
    setProperty("identityId", identityId);
    return this;
  }

  public SpaceEntity setDisplayName(String displayName) {
    setProperty("displayName", displayName);
    return this;
  }

  public String getDisplayName() {
    return getString("displayName");
  }

  public SpaceEntity setTemplateId(Long templateId) {
    setProperty("templateId", templateId == null ? "0" : templateId.toString());
    return this;
  }

  public long getTemplateId() {
    String templateId = getString("templateId");
    return StringUtils.isBlank(templateId) ? 0l : Long.parseLong(templateId);
  }

  public SpaceEntity setCategoryIds(List<Long> categoryIds) {
    setProperty("categoryIds", CollectionUtils.isNotEmpty(categoryIds) ? categoryIds : null);
    return this;
  }

  @SuppressWarnings("unchecked")
  public List<Long> getCategoryIds() {
    return (List<Long>) getProperty("categoryIds");
  }

  public SpaceEntity setSovereign(boolean sovereign) {
    setProperty("sovereign", sovereign);
    return this;
  }

  public Boolean getSovereign() {
    Object sovereign = getProperty("sovereign");
    return sovereign == null ? null : ((Boolean) sovereign).booleanValue();
  }

  public SpaceEntity setUrl(String url) {
    setProperty("url", url);
    return this;
  }

  public String getUrl() {
    return getString("url");
  }

  public SpaceEntity setGroupId(String groupId) {
    setProperty("groupId", groupId);
    return this;
  }

  public String getGroupId() {
    return getString("groupId");
  }

  public SpaceEntity setBannerId(String bannerId) {
    setProperty("bannerId", bannerId);
    return this;
  }

  public String getBannerId() {
    return getString("bannerId");
  }

  public SpaceEntity setAvatarId(String avatarId) {
    setProperty("avatarId", avatarId);
    return this;
  }

  public String getAvatarId() {
    return getString("avatarId");
  }

  public SpaceEntity setPrettyName(String prettyName) {
    setProperty("prettyName", prettyName);
    return this;
  }

  public String getPrettyName() {
    return getString("prettyName");
  }

  public SpaceEntity setPublicSiteId(Long publicSiteId) {
    setProperty("publicSiteId", publicSiteId);
    return this;
  }

  public Long getPublicSiteId() {
    return (Long) getProperty("publicSiteId");
  }

  public SpaceEntity setPublicSiteName(String publicSiteName) {
    setProperty("publicSiteName", publicSiteName);
    return this;
  }

  public String getPublicSiteName() {
    return (String) getProperty("publicSiteName");
  }

  public SpaceEntity setPublicSiteVisibility(String publicSiteVisibility) {
    setProperty("publicSiteVisibility", publicSiteVisibility);
    return this;
  }

  public String getPublicSiteVisibility() {
    return getString("publicSiteVisibility");
  }

  public SpaceEntity setHasBindings(boolean hasBindings) {
    setProperty("hasBindings", hasBindings);
    return this;
  }

  public SpaceEntity setTotalBoundUsers(Long totalBoundUsers) {
    setProperty("totalBoundUsers", totalBoundUsers);
    return this;
  }

  public Long getTotalBoundUsers() {
    return (Long) getProperty("totalBoundUsers");
  }

  public String hasBindings() {
    return getString("hasBindings");
  }

  public SpaceEntity setAvatarUrl(String avatarUrl) {
    setProperty("avatarUrl", avatarUrl);
    return this;
  }

  public String getAvatarUrl() {
    return getString("avatarUrl");
  }

  public SpaceEntity setBannerUrl(String bannerUrl) {
    setProperty("bannerUrl", bannerUrl);
    return this;
  }

  public String getBannerUrl() {
    return getString("bannerUrl");
  }

  public SpaceEntity setVisibility(String visibility) {
    setProperty("visibility", visibility);
    return this;
  }

  public String getVisibility() {
    return getString("visibility");
  }

  public SpaceEntity setSubscription(String subscription) {
    setProperty("subscription", subscription);
    return this;
  }

  public String getSubscription() {
    return getString("subscription");
  }

  public SpaceEntity setDescription(String description) {
    setProperty("description", description);
    return this;
  }

  public String getDescription() {
    return getString("description");
  }

  public SpaceEntity setIsManager(boolean isManager) {
    setProperty("isManager", isManager);
    return this;
  }

  public Boolean getIsManager() {
    return (Boolean) getProperty("isManager");
  }

  public SpaceEntity setIsRedactor(boolean isRedactor) {
    setProperty("isRedactor", isRedactor);
    return this;
  }

  public Boolean getIsRedactor() {
    return (Boolean) getProperty("isRedactor");
  }

  public SpaceEntity setIsPublisher(boolean isPublisher) {
    setProperty("isPublisher", isPublisher);
    return this;
  }

  public Boolean getIsPublisher() {
    return (Boolean) getProperty("isPublisher");
  }

  public SpaceEntity setIsParentSpace(boolean isParentSpace) {
    setProperty("isParentSpace", isParentSpace);
    return this;
  }

  public Boolean getIsParentSpace() {
    return (Boolean) getProperty("isParentSpace");
  }

  public SpaceEntity setCreatedTime(String creationTime) {
    setProperty("createdTime", creationTime);
    return this;
  }

  public String getCreatedTime() {
    return (String) getProperty("createdTime");
  }

  public SpaceEntity setCanEdit(boolean canEdit) {
    setProperty("canEdit", canEdit);
    return this;
  }

  public Boolean getCanEdit() {
    return (Boolean) getProperty("canEdit");
  }

  public SpaceEntity setCanDelete(boolean canDelete) {
    setProperty("canDelete", canDelete);
    return this;
  }

  public Boolean getCanDelete() {
    return (Boolean) getProperty("canDelete");
  }

  public SpaceEntity setCanManagePublicSite(boolean canDelete) {
    setProperty("canManagePublicSite", canDelete);
    return this;
  }

  public Boolean getCanManagePublicSite() {
    return (Boolean) getProperty("canManagePublicSite");
  }

  public SpaceEntity setCanRedactOnSpace(boolean canRedactOnSpace) {
    setProperty("canRedactOnSpace", canRedactOnSpace);
    return this;
  }

  public Boolean getCanRedactOnSpace() {
    return (Boolean) getProperty("canRedactOnSpace");
  }

  public SpaceEntity setCanEditNavigations(boolean canEditNavigations) {
    setProperty("canEditNavigations", canEditNavigations);
    return this;
  }

  public Boolean getCanEditNavigations() {
    return (Boolean) getProperty("canEditNavigations");
  }

  public SpaceEntity setSiteId(String siteId) {
    setProperty("siteId", siteId);
    return this;
  }

  public String getSiteId() {
    return (String) getProperty("siteId");
  }

  public SpaceEntity setManagers(LinkEntity managers) {
    setProperty("managers", managers.getData());
    return this;
  }

  public String getManagers() {
    return getString("managers");
  }

  public SpaceEntity setManagersCount(int managersCount) {
    setProperty("managersCount", managersCount);
    return this;
  }

  public Integer getManagersCount() {
    return (Integer) getProperty("managersCount");
  }

  public SpaceEntity setRedactors(LinkEntity redactors) {
    setProperty("redactors", redactors.getData());
    return this;
  }

  public String getRedactors() {
    return getString("redactors");
  }

  public SpaceEntity setRedactorsCount(int redactorsCount) {
    setProperty("redactorsCount", redactorsCount);
    return this;
  }

  public Integer getRedactorsCount() {
    return (Integer) getProperty("redactorsCount");
  }

  public SpaceEntity setPublishers(LinkEntity publishers) {
    setProperty("publishers", publishers.getData());
    return this;
  }

  public String getPublishers() {
    return getString("publishers");
  }

  public SpaceEntity setPublishersCount(int publishersCount) {
    setProperty("publishersCount", publishersCount);
    return this;
  }

  public Integer getPublishersCount() {
    return (Integer) getProperty("publishersCount");
  }

  public SpaceEntity setPendingUsersCount(int pendingUsersCount) {
    setProperty("pendingUsersCount", pendingUsersCount);
    return this;
  }

  public Integer getPendingUsersCount() {
    return (Integer) getProperty("pendingUsersCount");
  }

  public SpaceEntity setInvitedUsersCount(int invitedUsersCount) {
    setProperty("invitedUsersCount", invitedUsersCount);
    return this;
  }

  public Integer getInvitedUsersCountCount() {
    return (Integer) getProperty("invitedUsersCount");
  }

  public SpaceEntity setIsMember(boolean isMember) {
    setProperty("isMember", isMember);
    return this;
  }

  public Boolean getIsMember() {
    return (Boolean) getProperty("isMember");
  }

  public SpaceEntity setIsParentSpaceMember(boolean isParentSpaceMember) {
    setProperty("isParentSpaceMember", isParentSpaceMember);
    return this;
  }

  /**
   * @return whether the signed-in user is a member of the parent space, or
   *         <code>null</code> when the space has no parent, the user is
   *         anonymous or the entity is built for another user
   */
  public Boolean getIsParentSpaceMember() {
    return (Boolean) getProperty("isParentSpaceMember");
  }

  public SpaceEntity setMembers(LinkEntity members) {
    setProperty("members", members.getData());
    return this;
  }

  public String getMembers() {
    return getString("members");
  }

  public SpaceEntity setPending(LinkEntity pending) {
    setProperty("pending", pending.getData());
    return this;
  }

  public String getPending() {
    return getString("pending");
  }

  public SpaceEntity setMembersCount(int membersCount) {
    setProperty("membersCount", membersCount);
    return this;
  }

  public Integer getMembersCount() {
    return (Integer) getProperty("membersCount");
  }

  public SpaceEntity setIsPending(boolean isPending) {
    setProperty("isPending", isPending);
    return this;
  }

  public SpaceEntity setIsUserBound(boolean isUserBound) {
    setProperty("isUserBound", isUserBound);
    return this;
  }

  public Boolean getIsUserBound() {
    return (Boolean) getProperty("isUserBound");
  }

  public Boolean getIsPending() {
    return (Boolean) getProperty("isPending");
  }

  public SpaceEntity setIsInvited(boolean isInvited) {
    setProperty("isInvited", isInvited);
    return this;
  }

  public Boolean getIsInvited() {
    return (Boolean) getProperty("isInvited");
  }

  public SpaceEntity setInvitedMembers(List<Identity> invitedIdentities) {
    setProperty("invitedMembers", invitedIdentities);
    return this;
  }

  public List<Identity> getInvitedMembers() {
    return (List<Identity>) getProperty("invitedMembers");
  }

  public SpaceEntity setExternalInvitedUsers(List<String> externalInvitedUsers) {
    setProperty("externalInvitedUsers", externalInvitedUsers);
    return this;
  }

  public List<String> getExternalInvitedUsers() {
    return (List<String>) getProperty("externalInvitedUsers");
  }

  public String getIsFavorite() {
    return getString("isFavorite");
  }

  public SpaceEntity setIsFavorite(String isFavorite) {
    setProperty("isFavorite", isFavorite);
    return this;
  }

  public String getIsMuted() {
    return getString("isMuted");
  }

  public SpaceEntity setIsMuted(String isMuted) {
    setProperty("isMuted", isMuted);
    return this;
  }

  public Map<String, Long> getUnreadItems() {
    return (Map<String, Long>) getProperty("unread");
  }

  public SpaceEntity setUnreadItems(Map<String, Long> getUnreadItems) {
    setProperty("unread", getUnreadItems);
    return this;
  }

  public SpaceEntity setParentSpaceId(Long parentSpaceId) {
    setProperty("parentSpaceId", parentSpaceId);
    return this;
  }

  /**
   * @return the parent space identifier carried by the payload: a positive id
   *         to attach the space to that parent, <code>0</code> to detach it
   *         from its parent, or <code>null</code> when the property carries no
   *         value at all, in which case the existing parent relation must be
   *         left untouched
   *         <p>
   *         Over REST, <em>only an absent key</em> yields that last case. The
   *         JSON binder feeds this entity through
   *         {@link #setParentSpaceId(Long)} and converts whatever the payload
   *         holds to a number first, so an explicit <code>null</code> and any
   *         unparsable value both arrive here as <code>0</code> - the detach
   *         sentinel. A REST caller therefore cannot reach the
   *         <code>String</code> branch nor produce a stored <code>null</code>;
   *         those guard programmatic callers only. That the binder
   *         manufactures the detach sentinel out of "no value expressed" is a
   *         defect of this contract, tracked separately: <code>0</code> cannot
   *         safely mean detach while the transport produces it by accident.
   */
  public Long getParentSpaceId() {
    Object value = getProperty("parentSpaceId");
    switch (value) {
    case Number number -> {
      return number.longValue();
    }
    case String s -> {
      try {
        return Long.parseLong(s);
      } catch (NumberFormatException e) {
        return null;
      }
    }
    case null, default -> {
      return null;
    }
    }
  }

  public SpaceEntity setExtendedProperties(Map<String, String> extendedProperties) {
    setProperty("extendedProperties", extendedProperties);
    return this;
  }

  public Map<String, String> getExtendedProperties() {
    return (Map<String, String>) getProperty("extendedProperties");
  }
}
