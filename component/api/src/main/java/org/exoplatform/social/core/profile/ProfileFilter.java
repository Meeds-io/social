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
package org.exoplatform.social.core.profile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.social.common.Utils;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.search.Sorting;

import io.meeds.social.people.model.PeopleDirectoryFilter;

/**
 * This class using for filter profile of identity
 */
public class ProfileFilter implements Cloneable {
  /* filer by user profile name*/
  /** The name. */
  private String name;
  /* filer by user profile position*/
  /** The position. */
  private String position;
  /* filer by user profile company*/
  /** The company. */
  private String company;
  /* filer by user profile professional*/
  /** The skills. */
  private String skills;

  /**
   * Whether search on email field or not
   */
  private boolean searchEmail;

  /**
   * Whether the search on the e-mail field matches every address, the ones
   * their owners hide and the ones the platform does not display included.
   * Left off, it matches only the addresses displayed to the viewer. Only a
   * request made by an administrator turns it on.
   */
  private boolean searchHiddenEmail;

  /**
   * Whether search on userName field or not
   */
  private boolean searchUserName;

  /** Used for unified search */
  private String all;

  /** the list of identity to be excluded from profile filter **/
  private List<Identity> excludedIdentityList;
  
  /** the list of remoteId who online on system**/
  private List<String> onlineRemoteIds;

  /** Current viewer identity */
  private Identity viewerIdentity;

  /** Filter by user type {internal, external}. */
  private String userType;

  /** Filter by enrollment status. */
  private String enrollmentStatus;

  /** Filter by user login status {connected, never connected}. */
  private Boolean isConnected;

  private List<String> remoteIds = null;

  private List<String> groupIds = null;

  /**
   * Restricts {@link #groupIds} to a given membership type
   */
  private String membershipType;

  /**
   * When true, {@link #groupIds} matches both direct members and members inherited through nested
   * groups. When false (default), only direct members are matched.
   */
  private boolean includeInheritedMemberships = false;

  private Sorting sorting;

  private Map<String, String> profileSettings;

  private boolean isEnabled = true;

  private boolean wildcardSearch = true;

  /*
   * The filter of the People Directory instance serving the list: every
   * listed user must match it, whatever the other criteria
   */
  private PeopleDirectoryFilter directoryFilter;

  /**
   * The space groups through which a guest viewer sees other users, set with
   * {@link #guestIdentityId} only.
   */
  private List<String>          viewerSpaceGroupIds;

  /**
   * The social identity id of a guest viewer whose list is restricted to
   * themself, their confirmed connections and the members of
   * {@link #viewerSpaceGroupIds}; null when no guest restriction applies.
   */
  private Long                  guestIdentityId;

  public ProfileFilter() {
    this("");
  }

  public ProfileFilter(String query) {
    this.name = query;
    this.position = "";
    this.company = "";
    this.skills = "";
    this.excludedIdentityList = new ArrayList<>();
    this.onlineRemoteIds = new ArrayList<>();
    this.all = "";
    this.profileSettings = new HashMap<>();
  }

  /**
   * Enable email searching
   * 
   * @param searchEmail
   */
  public void setSearchEmail(boolean searchEmail) {
    this.searchEmail = searchEmail;
  }

  /**
   * Whether enable email in search or not
   * @return
   */
  public boolean isSearchEmail() {
    return searchEmail;
  }

  /**
   * Makes the e-mail search, and the e-mail criterion of the profile
   * settings, match every address
   *
   * @param searchHiddenEmail true to match the hidden addresses too
   */
  public void setSearchHiddenEmail(boolean searchHiddenEmail) {
    this.searchHiddenEmail = searchHiddenEmail;
  }

  /**
   * @return true when the e-mail search matches every address, false when it
   *         matches the addresses displayed to the viewer only
   */
  public boolean isSearchHiddenEmail() {
    return searchHiddenEmail;
  }

  /**
   * Enable userName searching
   *
   * @param searchUserName
   */
  public void setSearchUserName(boolean searchUserName) {
    this.searchUserName = searchUserName;
  }

  /**
   * Whether enable userName in search or not
   * @return
   */
  public boolean isSearchUserName() {
    return searchUserName;
  }

  /**
   * Gets the position.
   *
   * @return the position
   */
  public String getPosition() { return position; }

  /**
   * Sets the position.
   *
   * @param position the new position
   */
  public void setPosition(String position) { 
    this.position = position; 
  }

  /**
   * Gets the company.
   *
   * @return the company
   */
  public String getCompany() { return company; }

  /**
   * Sets the company.
   *
   * @param company the new company
   */
  public void setCompany(String company) {
    this.company = company;
  }

  /**
   * Gets the skills.
   *
   * @return the skills
   */
  public String getSkills() { return skills;}

  /**
   * Sets the skills.
   *
   * @param skills the new skills
   */
  public void setSkills(String skills) {
    this.skills = skills;
  }

  /**
   * Sets the name.
   *
   * @param name the new name
   */
  public void setName(String name) {
    this.name = name;
  }

  /**
   * Gets the name.
   *
   * @return the name
   */
  public String getName() { return name; }

  /**
   * Sets the excludedIdentityList
   *
   * @param excludedIdentityList
   * @since  1.2.0-GA
   */
  public void setExcludedIdentityList(List<Identity> excludedIdentityList) {
    this.excludedIdentityList = excludedIdentityList;
  }

  /**
   * Gets the excludedIdentityList
   * @return the excludedIdentityList
   * @since  1.2.0-GA
   */
  public List<Identity> getExcludedIdentityList() {
    return this.excludedIdentityList;
  }
  
  /**
   * Sets the onlineRemoteIds
   *
   * @param onlineRemoteIds
   * @since  4.0.2-GA and 4.1.0-GA
   */
  public void setOnlineRemoteIds(List<String> onlineRemoteIds) {
    this.onlineRemoteIds = onlineRemoteIds;
  }

  /**
   * Gets the onlineRemoteIds
   * @return the onlineRemoteIds
   * @since  4.0.2-GA and 4.1.0-GA
   */
  public List<String> getOnlineRemoteIds() {
    return this.onlineRemoteIds;
  }

  public String getAll() {
    return all;
  }

  public void setAll(String all) {
    this.all = Utils.processUnifiedSearchCondition(all);
  }

  public boolean isSortingEmpty() {
    return sorting == null;
  }

  public Sorting getSorting() {
    if (sorting == null) {
      return new Sorting(Sorting.SortBy.LASTNAME, Sorting.OrderBy.ASC);
    }
    return sorting;
  }

  public void setSorting(Sorting sorting) {
    this.sorting = sorting;
  }

  public String getUserType() {
    return userType;
  }

  public void setUserType(String userType) {
    this.userType = userType;
  }

  public String getEnrollmentStatus() { return enrollmentStatus; }

  public void setEnrollmentStatus(String enrollmentStatus) {
    this.enrollmentStatus = enrollmentStatus;
  }

  public Boolean isConnected() {
    return isConnected;
  }

  public void setConnected(Boolean isConnected) {
    this.isConnected = isConnected;
  }

  public Identity getViewerIdentity() {
    return viewerIdentity;
  }

  public void setViewerIdentity(Identity currentIdentity) {
    if (currentIdentity == null && this.viewerIdentity != null && this.excludedIdentityList != null) {
      this.excludedIdentityList.remove(this.viewerIdentity);
    }
    this.viewerIdentity = currentIdentity;
    if (currentIdentity == null) {
      return;
    }
    if(this.excludedIdentityList == null) {
      this.excludedIdentityList = new ArrayList<>();
    }
    if(!this.excludedIdentityList.contains(currentIdentity)) {
      this.excludedIdentityList.add(this.viewerIdentity);
    }
  }

  public void setRemoteIds(List<String> remoteIds) {
    this.remoteIds = remoteIds;
  }

  public List<String> getRemoteIds() {
    return remoteIds;
  }

  public void setGroupIds(List<String> groupIds) {
    this.groupIds = groupIds;
  }

  public List<String> getGroupIds() {
    return groupIds;
  }

  public void setMembershipType(String membershipType) {
    this.membershipType = membershipType;
  }

  public String getMembershipType() {
    return membershipType;
  }

  public void setIncludeInheritedMemberships(boolean includeInheritedMemberships) {
    this.includeInheritedMemberships = includeInheritedMemberships;
  }

  public boolean isIncludeInheritedMemberships() {
    return includeInheritedMemberships;
  }

  /**
   * @return the isEnabled
   */
  public boolean isEnabled() {
    return isEnabled;
  }

  /**
   * @param isEnabled the enabled to set
   */
  public void setEnabled(boolean isEnabled) {
    this.isEnabled = isEnabled;
  }

  public boolean isWildcardSearch() {
    return wildcardSearch;
  }

  public void setWildcardSearch(boolean exactSearch) {
    this.wildcardSearch = exactSearch;
  }

  public Map<String, String> getProfileSettings() {
    return profileSettings;
  }

  public void setProfileSettings(Map<String, String> profileSettings) {
    this.profileSettings = profileSettings;
  }

  public PeopleDirectoryFilter getDirectoryFilter() {
    return directoryFilter;
  }

  public void setDirectoryFilter(PeopleDirectoryFilter directoryFilter) {
    this.directoryFilter = directoryFilter;
  }

  public List<String> getViewerSpaceGroupIds() {
    return viewerSpaceGroupIds;
  }

  public void setViewerSpaceGroupIds(List<String> viewerSpaceGroupIds) {
    this.viewerSpaceGroupIds = viewerSpaceGroupIds;
  }

  public Long getGuestIdentityId() {
    return guestIdentityId;
  }

  public void setGuestIdentityId(Long guestIdentityId) {
    this.guestIdentityId = guestIdentityId;
  }

  /**
   * @return true when no criterion needs the profile index: an empty filter is
   *         served from the database, which applies neither the directory
   *         filter nor the guest restriction
   */
  public boolean isEmpty() {
    return this.directoryFilter == null
        && this.guestIdentityId == null
        && this.viewerSpaceGroupIds == null
        && StringUtils.isBlank(this.all)
        && StringUtils.isBlank(this.name)
        && StringUtils.isBlank(this.company)
        && StringUtils.isBlank(this.position)
        && StringUtils.isBlank(this.skills)
        && (this.profileSettings == null || this.profileSettings.isEmpty());
  }

  @Override
  public ProfileFilter clone() throws CloneNotSupportedException {
    return (ProfileFilter) super.clone();
  }
}
