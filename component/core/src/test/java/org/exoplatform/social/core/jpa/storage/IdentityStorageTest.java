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

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.MembershipHandler;
import org.exoplatform.services.organization.MembershipType;
import org.exoplatform.services.organization.MembershipTypeHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.social.core.identity.SpaceMemberFilterListAccess;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.IdentityWithRelationship;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileSearchConnector;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.jpa.storage.dao.SpaceMemberDAO;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.model.AvatarAttachment;
import org.exoplatform.social.core.model.BannerAttachment;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.search.Sorting;
import org.exoplatform.social.core.search.Sorting.OrderBy;
import org.exoplatform.social.core.search.Sorting.SortBy;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.core.storage.cache.CachedSpaceStorage;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.storage.cache.model.key.IdentityKey;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.mockito.ArgumentCaptor;

import io.meeds.social.identity.permission.entity.UserPermissionEntity;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import jakarta.persistence.EntityManager;
import lombok.SneakyThrows;

public class IdentityStorageTest extends AbstractCoreTest {
  private IdentityStorage identityStorage;
  private SpaceStorage spaceStorage;
  private CachedSpaceStorage cachedSpaceStorage;
  private List<Identity> tearDownIdentityList;
  private List<Space> tearDownSpaceList;

  public void setUp() throws Exception {
    super.setUp();
    identityStorage = getService(IdentityStorage.class);
    spaceStorage = getService(SpaceStorage.class);
    cachedSpaceStorage = getService(CachedSpaceStorage.class);

    assertNotNull("identityStorage must not be null", identityStorage);
    tearDownIdentityList = new ArrayList<Identity>();
    tearDownSpaceList = new ArrayList<Space>();
  }

  /**
   * Tests {@link IdenityStorage#saveIdentity(Identity)}
   *
   */
  public void testSaveIdentity() {
    Identity tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, "identity1");
    identityStorage.saveIdentity(tobeSavedIdentity);

    assertNotNull(tobeSavedIdentity.getId());

    final String updatedRemoteId = "identity-updated";

    tobeSavedIdentity.setRemoteId(updatedRemoteId);

    identityStorage.saveIdentity(tobeSavedIdentity);

    Identity gotIdentity = identityStorage.findIdentityById(tobeSavedIdentity.getId());

    assertEquals(updatedRemoteId, gotIdentity.getRemoteId());
    tearDownIdentityList.add(gotIdentity);
    
  }

  /**
   * Tests {@link IdentityStorage#getEnabledUsernames(boolean, String, int)}:
   * the enabled, non-deleted users by ascending username after the given one,
   * the external ones left out when asked; each of the four named queries runs
   * on the test database.
   */
  public void testGetEnabledUsernames() throws Exception {
    createUserIdentity("sendalluser1", false);
    createUserIdentity("sendalluser2", true);
    Identity disabledUser = createUserIdentity("sendalluser3", false);
    identityStorage.processEnabledIdentity(disabledUser, false);
    Identity deletedUser = createUserIdentity("sendalluser4", false);
    identityStorage.deleteIdentity(deletedUser);
    createUserIdentity("sendalluser5", false);
    Identity space = new Identity(SpaceIdentityProvider.NAME, "sendalluser6");
    identityStorage.saveIdentity(space);
    tearDownIdentityList.add(space);

    List<String> usernames = identityStorage.getEnabledUsernames(false, null, 0);
    assertTrue("Usernames " + usernames, usernames.containsAll(List.of("sendalluser1", "sendalluser2", "sendalluser5")));
    assertFalse("Usernames " + usernames, usernames.contains("sendalluser3"));
    assertFalse("Usernames " + usernames, usernames.contains("sendalluser4"));
    assertFalse("Usernames " + usernames, usernames.contains("sendalluser6"));
    List<String> sortedUsernames = new ArrayList<>(usernames);
    Collections.sort(sortedUsernames);
    assertEquals("Usernames are not sorted", sortedUsernames, usernames);

    List<String> internalUsernames = identityStorage.getEnabledUsernames(true, null, 0);
    assertTrue("Internal usernames " + internalUsernames,
               internalUsernames.containsAll(List.of("sendalluser1", "sendalluser5")));
    assertFalse("Internal usernames " + internalUsernames, internalUsernames.contains("sendalluser2"));

    assertEquals(List.of("sendalluser2", "sendalluser5"), identityStorage.getEnabledUsernames(false, "sendalluser1", 2));
    assertEquals(List.of("sendalluser5"), identityStorage.getEnabledUsernames(true, "sendalluser1", 1));
  }

  /**
   * Tests {@link IdenityStorage#processEnabledIdentity(Identity)}
   */
  public void testEnableIdentity() {
    final String remoteUser = "user";
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, remoteUser);
    identityStorage.saveIdentity(identity);

    String id = identity.getId();

    //
    assertNotNull(identity.getId());
    //
    identityStorage.processEnabledIdentity(identity, false);

    identity = identityStorage.findIdentityById(id);
    assertFalse(identity.isEnable());

    //
    identityStorage.processEnabledIdentity(identity, true);

    identity = identityStorage.findIdentityById(id);
    assertTrue(identity.isEnable());

    tearDownIdentityList.add(identity);
  }

  /**
   * Tests {@link IdenityStorage#deleteIdentity(Identity)}
   *
   */
  public void testDeleteIdentity() {
    final String username = "username";
    Identity tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, username);
    identityStorage.saveIdentity(tobeSavedIdentity);

    assertNotNull(tobeSavedIdentity.getId());

    identityStorage.deleteIdentity(tobeSavedIdentity);

    tobeSavedIdentity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, username);
    assertTrue("tobeSavedIdentity must be mark as deleted", tobeSavedIdentity.isDeleted());

    // Delete identity with loaded profile
    {
      tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, username);
      identityStorage.saveIdentity(tobeSavedIdentity);
      assertNotNull("tobeSavedIdentity.getId() must not be null.", tobeSavedIdentity.getId());
      assertNull("tobeSavedIdentity.getProfile().getId() must be null.", tobeSavedIdentity.getProfile().getId());
      Profile profile = identityStorage.loadProfile(tobeSavedIdentity.getProfile());
      tobeSavedIdentity.setProfile(profile);
      assertNotNull("tobeSavedIdentity.getProfile().getId() must not be null", tobeSavedIdentity.getProfile().getId());

      identityStorage.deleteIdentity(tobeSavedIdentity);
      assertNotNull("tobeSavedIdentity.getId() must not be null", tobeSavedIdentity.getId());
      try {
        identityStorage.findIdentityById(tobeSavedIdentity.getId());
      } catch (Exception e1) {
        assert false : "can't update avatar" + e1 ;
      }

    }
  }

  /**
   * Writing one profile property leaves every other stored value as it is: a
   * value cleared after a caller read its copy of the profile stays cleared.
   */
  public void testUpdateProfilePropertyKeepsTheOtherStoredValues() {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, "usernameProfileProperty");
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);
    Profile profile = identity.getProfile();
    profile.setProperty(Profile.POSITION, "developer");
    profile.setProperty("department", "sales");
    identityStorage.saveProfile(profile);

    Profile cleared = identityStorage.loadProfile(new Profile(identity));
    cleared.setProperty("department", "");
    identityStorage.updateProfile(cleared);

    identityStorage.updateProfileProperty(identity.getId(), Profile.LAST_LOGIN_TIME, "1234");

    Profile stored = identityStorage.loadProfile(new Profile(identity));
    assertEquals("1234", stored.getProperty(Profile.LAST_LOGIN_TIME));
    assertEquals("", stored.getProperty("department"));
    assertEquals("developer", stored.getProperty(Profile.POSITION));
  }

  /**
   * Tests that {@link IdenityStorage#hardDeleteIdentity(Identity)} prefixes
   * the retained profile email so the address can be reused by a new account,
   * exactly once whatever the number of deletion calls.
   */
  public void testHardDeleteIdentityPrefixesEmail() {
    final String username = "usernameDeletedEmail";
    final String email = "username.deleted.email@example.com";
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, username);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    Profile profile = identity.getProfile();
    profile.setProperty(Profile.EMAIL, email);
    identityStorage.saveProfile(profile);

    identityStorage.deleteIdentity(identity);
    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, username);
    assertTrue(identity.isDeleted());
    assertEquals(RDBMSIdentityStorageImpl.DELETED_EMAIL_PREFIX + email,
                 identityStorage.loadProfile(identity.getProfile()).getEmail());

    // a second deletion pass never prefixes twice
    identityStorage.hardDeleteIdentity(identity);
    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, username);
    assertEquals(RDBMSIdentityStorageImpl.DELETED_EMAIL_PREFIX + email,
                 identityStorage.loadProfile(identity.getProfile()).getEmail());
  }

  /**
   * Tests {@link IdenityStorage#findIdentityById(String)}
   *
   */
  public void testFindIdentityById() {
    final String remoteUser = "identity1";
    Identity toSaveIdentity = new Identity(OrganizationIdentityProvider.NAME, remoteUser);
    identityStorage.saveIdentity(toSaveIdentity);

    assertNotNull(toSaveIdentity.getId());

    Identity gotIdentityById = identityStorage.findIdentityById(toSaveIdentity.getId());

    assertNotNull(gotIdentityById);
    assertEquals(toSaveIdentity.getId(), gotIdentityById.getId());
    assertEquals(toSaveIdentity.getProviderId(), gotIdentityById.getProviderId());
    assertEquals(toSaveIdentity.getRemoteId(), gotIdentityById.getRemoteId());

    Identity notFoundIdentityByRemoteid = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, "not-found");

    assertNull(notFoundIdentityByRemoteid);

    Identity gotIdentityByRemoteId = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, remoteUser);

    assertNotNull(gotIdentityByRemoteId);
    assertEquals(gotIdentityByRemoteId.getId(), toSaveIdentity.getId());
    assertEquals(gotIdentityByRemoteId.getProviderId(), toSaveIdentity.getProviderId());
    assertEquals(gotIdentityByRemoteId.getRemoteId(), toSaveIdentity.getRemoteId());
    
    tearDownIdentityList.add(gotIdentityByRemoteId);
  }

  /**
   * Tests {@link IdentityStorage#sortIdentities}
   *
   */
  public void testSortIdentities() {
    List<String> remoteUsers = new ArrayList<>();
    for (int i = 0; i < 10; i++) {
      String remoteId = "sortIdentity" + i;
      remoteUsers.add(remoteId);
      Identity identity = new Identity(OrganizationIdentityProvider.NAME, remoteId);
      identityStorage.saveIdentity(identity);
      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, "user " + i);
      profile.setProperty(Profile.LAST_NAME, "user " + i);
      profile.setProperty(Profile.FULL_NAME, "user " + i);
      identityStorage.saveProfile(profile);
      tearDownIdentityList.add(identity);
    }
    List<String> sortIdentities = identityStorage.sortIdentities(remoteUsers,
                                                                 Profile.FULL_NAME,
                                                                 "asc",
                                                                 true);
    assertEquals(remoteUsers, sortIdentities);

    Identity identity1 = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, "sortIdentity1");
    identity1.setEnable(false);
    identityStorage.saveIdentity(identity1);

    sortIdentities = identityStorage.sortIdentities(remoteUsers,
                                                    Profile.FULL_NAME,
                                                    "asc");
    assertEquals(9, sortIdentities.size());

    sortIdentities = identityStorage.sortIdentities(remoteUsers,
                                                    Profile.FULL_NAME,
                                                    "asc",
                                                    false);
    assertEquals(10, sortIdentities.size());
  }

  /**
   * Tests {@link IdenityStorage#findIdentity(String, String)}
   *
   */
  public void testFindIdentity() {
    final String userName = "username";

    Identity tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, userName);
    identityStorage.saveIdentity(tobeSavedIdentity);
    tearDownIdentityList.add(tobeSavedIdentity);

    Identity foundIdentity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName);

    assertNotNull(foundIdentity);
    assertNotNull(foundIdentity.getId());
    assertEquals(OrganizationIdentityProvider.NAME, foundIdentity.getProviderId());
    assertEquals(userName, foundIdentity.getRemoteId());
    tearDownIdentityList.add(foundIdentity);
  }

  /**
   * Tests {@link IdenityStorage#saveProfile(Profile)}
   *
   */
  public void testSaveProfile() {
    final String userName = "username";
    final String firstName = "FirstName";
    final String lastName = "LastName";
    Identity tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, userName);
    identityStorage.saveIdentity(tobeSavedIdentity);
    tearDownIdentityList.add(tobeSavedIdentity);

    Profile tobeSavedProfile = tobeSavedIdentity.getProfile();

    tobeSavedProfile.setProperty(Profile.USERNAME, userName);
    tobeSavedProfile.setProperty(Profile.FIRST_NAME, firstName);
    tobeSavedProfile.setProperty(Profile.LAST_NAME, lastName);

    assertTrue(tobeSavedProfile.hasChanged());
    identityStorage.saveProfile(tobeSavedProfile);
    assertFalse(tobeSavedProfile.hasChanged());

    assertNotNull(tobeSavedProfile.getId());

    assertEquals(userName, tobeSavedProfile.getProperty(Profile.USERNAME));
    assertEquals(firstName, tobeSavedProfile.getProperty(Profile.FIRST_NAME));
    assertEquals(lastName, tobeSavedProfile.getProperty(Profile.LAST_NAME));
    assertEquals(firstName + " " + lastName, tobeSavedProfile.getFullName());
    tearDownIdentityList.add(identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName));
  }

  /**
   * Tests {@link IdenityStorage#loadProfile(Profile)}
   *
   */
  public void testLoadProfile() throws Exception {
    final String username = "username";
    Identity tobeSavedIdentity = new Identity(OrganizationIdentityProvider.NAME, username);
    identityStorage.saveIdentity(tobeSavedIdentity);
    tearDownIdentityList.add(tobeSavedIdentity);
    Profile tobeSavedProfile = tobeSavedIdentity.getProfile();
    tobeSavedProfile.setProperty(Profile.USERNAME, username);

    assertTrue(tobeSavedProfile.hasChanged());
    tobeSavedProfile = identityStorage.loadProfile(tobeSavedProfile);
    assertFalse(tobeSavedProfile.hasChanged());

    assertNotNull(tobeSavedProfile.getId());
    assertEquals(username, tobeSavedProfile.getProperty(Profile.USERNAME));
    
    // Test in case loading an user has dot characters in name.
    InputStream inputStream = getClass().getResourceAsStream("/eXo-Social.png");
    AvatarAttachment avatarAttachment = new AvatarAttachment(null, "avatar", "png", inputStream, System.currentTimeMillis());
    inputStream = getClass().getResourceAsStream("/eXo-Social.png");
    BannerAttachment bannerAttachment = new BannerAttachment(null, "banner", "png", inputStream, System.currentTimeMillis());
    String userDotName = "user.name";
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, userDotName);
    Profile profile = new Profile(identity);
    identity.setProfile(profile);
    profile.setProperty(Profile.AVATAR, avatarAttachment);
    profile.setProperty(Profile.BANNER, bannerAttachment);

    identityStorage.saveIdentity(identity);
    identityStorage.saveProfile(profile);

    profile = identityStorage.loadProfile(profile);

    String gotAvatarURL = profile.getAvatarUrl();
    assertNotNull(gotAvatarURL);
    assertEquals(LinkProvider.buildAvatarURL(OrganizationIdentityProvider.NAME, profile.getId(), true, profile.getAvatarLastUpdated()), gotAvatarURL);

    String gotBannerURL = profile.getBannerUrl();
    assertNotNull(gotBannerURL);
    assertEquals(LinkProvider.buildBannerURL(OrganizationIdentityProvider.NAME, profile.getId(), true, profile.getBannerLastUpdated()), gotBannerURL);

    tearDownIdentityList.add(identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userDotName));

    tearDownIdentityList.add(identityStorage.findIdentity(OrganizationIdentityProvider.NAME, username));
  }

  public void testLoadProfileByReloadCreatedProfileNode() throws Exception {
    String providerId = "organization";
    String remoteId = "username";
    Identity identity = new Identity(providerId, remoteId);

    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);
    String profileId;
    //this code snippet will create profile node for test case
    {
      //create new profile in db without data (lazy creating)
      Profile profile = new Profile(identity);
      assertFalse(profile.hasChanged());
      profile = identityStorage.loadProfile(profile);
      assertFalse(profile.hasChanged());
      profileId = profile.getId();
    }

    //here is the testcase
    {
      Profile profile = new Profile(identity);
      assertFalse(profile.hasChanged());
      profile = identityStorage.loadProfile(profile);
      assertFalse(profile.hasChanged());
      assertEquals(profileId, profile.getId());
    }
  }

  /**
   * A stored text reads back as a list only when the whole text is a JSON
   * array of JSON objects under JSON's own grammar, so a bracketed text, one
   * the lenient org.json parser accepts included, keeps its value through a
   * whole-profile write, as the one made at each login.
   */
  public void testProfileTextReadsBackAsListOnlyWhenArrayOfObjects() {
    RDBMSIdentityStorageImpl storage = getService(RDBMSIdentityStorageImpl.class);
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, "readBackUser");
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);
    Profile profile = new Profile(identity);
    profile.setProperty("bracketedText", "[Team A]");
    profile.setProperty("arrayOfTexts", "[\"a\",\"b\"]");
    profile.setProperty("arrayFollowedByText", "[{\"value\":\"a\"}] x]");
    profile.setProperty("arrayFollowedByNul", "[{\"value\":\"a\"}]\u0000 x]");
    profile.setProperty("arrayWithUnquotedName", "[{a:b}]");
    profile.setProperty("arrayWithSingleQuotes", "[{'a':'b'}]");
    profile.setProperty("arrayWithTrailingComma", "[{\"a\":\"b\"},]");
    profile.setProperty("objectWithSemicolon", "[{\"a\":\"b\";\"c\":\"d\"}]");
    profile.setProperty("objectWithRepeatedName", "[{\"value\":\"x\"},{\"value\":\"y\",\"value\":\"z\"}]");
    profile.setProperty("emptyArray", "[]");
    profile.setProperty("arrayOfValueObjects", "[{\"value\":\"a\"}]");
    profile.setProperty("arrayOfKeyValueObjects", "[{\"key\":\"k\",\"value\":\"v\"}]");
    storage.saveProfile(profile);
    restartTransaction();

    Profile readProfile = storage.loadProfile(new Profile(identity));
    assertReadBack(readProfile);

    storage.updateProfile(readProfile);
    restartTransaction();

    assertReadBack(storage.loadProfile(new Profile(identity)));
  }


  public void testFindIdentityByExistName() throws Exception {
    String providerId = "organization";
    String remoteId = "username";

    Identity identity = new Identity(providerId, remoteId);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, "FirstName");
    profile.setProperty(Profile.LAST_NAME, "LastName");
    profile.setProperty(Profile.FULL_NAME, "FirstName" + " " + "LastName");
    identityStorage.saveProfile(profile);
    identity.setProfile(profile);
    tearDownIdentityList.add(identity);
    final ProfileFilter filter = new ProfileFilter();
    filter.setName("First");
    final List<Identity> result = identityStorage.getIdentitiesByProfileFilter(providerId, filter, 0, 1, false);
    assertEquals(1, result.size());
  }

  public void testFindManyIdentitiesByExistName() throws Exception {
    final String providerId = "organization";

    final int total = 10;
    for (int i = 0; i <  total; i++) {
      String remoteId = "username" + i;
      Identity identity = new Identity(providerId, remoteId+i);
      identityStorage.saveIdentity(identity);
      tearDownIdentityList.add(identity);

      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, "FirstName"+ i);
      profile.setProperty(Profile.LAST_NAME, "LastName" + i);
      profile.setProperty(Profile.FULL_NAME, "FirstName" + i + " " + "LastName" + i);
      identityStorage.saveProfile(profile);
      identity.setProfile(profile);
    }

    final ProfileFilter filter = new ProfileFilter();
    filter.setName("FirstName");
    final List<Identity> result = identityStorage.getIdentitiesByProfileFilter(providerId, filter, 0, total, false);
    assertEquals(total, result.size());
  }

  public void testGetIdentitiesSorted() throws Exception {
    final int total = 10;
    String remoteIdPrefix = "username";
    for (int i = 0; i < 7; i++) {
      String remoteId = remoteIdPrefix + i;
      Identity identity = new Identity(OrganizationIdentityProvider.NAME, remoteId + i);
      identityStorage.saveIdentity(identity);
      tearDownIdentityList.add(identity);

      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, "FirstName" + i);
      profile.setProperty(Profile.LAST_NAME, "LastName" + i);
      profile.setProperty(Profile.FULL_NAME, "FirstName" + i + " " + "LastName" + i);
      identityStorage.saveProfile(profile);
      identity.setProfile(profile);
    }
    List<String> remoteIds = new ArrayList<>();
    for (int i = 7; i < total; i++) {
      String remoteId = remoteIdPrefix + i;
      Identity identity = new Identity(OrganizationIdentityProvider.NAME, remoteId + i);
      identityStorage.saveIdentity(identity);
      tearDownIdentityList.add(identity);
      if (i == total - 1) {
        remoteIds.add(identity.getRemoteId());
      }

      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, "FirstName" + i);
      profile.setProperty(Profile.LAST_NAME, "LastName" + i);
      profile.setProperty(Profile.FULL_NAME, "FirstName" + i + " " + "LastName" + i);
      profile.setProperty(Profile.EXTERNAL, "true");
      profile.setProperty(Profile.ENROLLMENT_DATE, new Date().getTime());
      identityStorage.saveProfile(profile);
      identity.setProfile(profile);
    }
    long offset = 0;
    long limit = Integer.MAX_VALUE;
    String providerId = OrganizationIdentityProvider.NAME;

    String sortDirection = OrderBy.ASC.name();

    String sortField = SortBy.FULLNAME.getFieldName();
    String fieldName = Profile.FULL_NAME;
    List<Identity> result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null,null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() >= total);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null,null, remoteIds, offset, limit);
    assertEquals(result.size(), 1);
    assertSorted(remoteIdPrefix, fieldName, result);

    fieldName = Profile.LAST_NAME;
    sortField = SortBy.LASTNAME.getFieldName();

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() >= total);
    assertSorted(remoteIdPrefix, fieldName, result);

    fieldName = Profile.FIRST_NAME;
    sortField = SortBy.FIRSTNAME.getFieldName();

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() >= total);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() >= total);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() >= total);
    assertSorted(remoteIdPrefix, fieldName, result);

    // filter users by type 
    sortField = SortBy.FULLNAME.getFieldName();
    fieldName = Profile.FULL_NAME;
    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, "internal", null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 7);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, "external", null, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 3);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, false, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 10);
    assertSorted(remoteIdPrefix, fieldName, result);
    
    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, true, null, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 0);
    assertSorted(remoteIdPrefix, fieldName, result);

    result = identityStorage.getIdentities(providerId, offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 10);
    assertSorted(remoteIdPrefix, fieldName, result);

    List<IdentityWithRelationship> result1 = identityStorage.getIdentitiesWithRelationships("1", 0, 20);
    assertTrue("Returned result count is not consistent", result1.size() == 10);
    assertSorted(remoteIdPrefix, fieldName, result);

    //filter users by enrolled status
    sortField = SortBy.FULLNAME.getFieldName();

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, "notEnrolled", offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 7);
    assertSorted(remoteIdPrefix, fieldName, result);

    // External users can be enrolled like the others: none of these
    // accounts signed in, so none is one that needs no enrollment
    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, "noEnrollmentPossible", offset, limit);
    assertEquals(0, result.size());

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, "noEnrollmentPossible", remoteIds, offset, limit);
    assertEquals(0, result.size());

    result = identityStorage.getIdentities(providerId, sortField, sortDirection, true, null, null, "enrolled", offset, limit);
    assertTrue("Returned result count is not consistent", result.size() == 3);
    assertSorted(remoteIdPrefix, fieldName, result);
  }

  public void testFindIdentityByNotExistName() throws Exception {
    String providerId = "organization";
    String remoteId = "username";

    Identity identity = new Identity(providerId, remoteId);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, "FirstName");
    profile.setProperty(Profile.LAST_NAME, "LastName");
    profile.setProperty(Profile.FULL_NAME, "FirstName" + " " + "LastName");
    identityStorage.saveProfile(profile);
    identity.setProfile(profile);
    final ProfileFilter filter = new ProfileFilter();
    filter.setName("notfound");
    final List<Identity> result = identityStorage.getIdentitiesByProfileFilter(providerId, filter, 0, 1, false);
    assertEquals(0, result.size());
  }

  /**
   * Tests {@link IdenityStorage#getIdentitiesByProfileFilterCount(String, ProfileFilter)}
   * 
   */
  public void testGetIdentitiesByProfileFilterCount() throws Exception {
    populateData();

    ProfileFilter pf = new ProfileFilter();
    int idsCount = identityStorage.getIdentitiesByProfileFilterCount("organization", pf);
    assertEquals(5, idsCount);
    
    pf.setPosition("developer");
    pf.setName("FirstName");
    
    idsCount = identityStorage.getIdentitiesByProfileFilterCount("organization", pf);
    assertEquals(5, idsCount);
    
    pf.setName("LastN");
    idsCount = identityStorage.getIdentitiesByProfileFilterCount("organization", pf);
    assertEquals(5, idsCount);
    
    //disable username1
    Identity identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, "username1");
    identityStorage.processEnabledIdentity(identity, false);
    assertEquals(4, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    pf.setRemoteIds(List.of("username1"));
    identityStorage.processEnabledIdentity(identity, true);
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    identityStorage.processEnabledIdentity(identity, false);
    pf.setRemoteIds(new ArrayList<>());
    
    //enable username1
    identityStorage.processEnabledIdentity(identity, true);
    assertEquals(5, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    //add external identity
    Identity externalIdentity = new Identity("organization", "username6");
    identityStorage.saveIdentity(externalIdentity);
    tearDownIdentityList.add(externalIdentity);

    //enrolled identity
    Identity enrolledIdentity = new Identity("organization", "username7");
    identityStorage.saveIdentity(enrolledIdentity);
    tearDownIdentityList.add(enrolledIdentity);

    //no enrollment possible identity
    Identity noEnrollmentPossibleIdentity = new Identity("organization", "username8");
    identityStorage.saveIdentity(noEnrollmentPossibleIdentity);
    tearDownIdentityList.add(noEnrollmentPossibleIdentity);

    Profile profile = new Profile(externalIdentity);
    profile.setProperty(Profile.FIRST_NAME, "FirstName6");
    profile.setProperty(Profile.LAST_NAME, "LastName6");
    profile.setProperty(Profile.FULL_NAME, "FirstName6 LastName6");
    profile.setProperty(Profile.EXTERNAL, "true");
    profile.setProperty("position", "developer");
    profile.setProperty("gender", "male");
    identity.setProfile(profile);
    identityStorage.saveProfile(profile);

    Profile enrolledProfile = new Profile(enrolledIdentity);
    enrolledProfile.setProperty(Profile.FIRST_NAME, "FirstName7");
    enrolledProfile.setProperty(Profile.LAST_NAME, "LastName7");
    enrolledProfile.setProperty(Profile.FULL_NAME, "FirstName7 LastName7");
    enrolledProfile.setProperty(Profile.ENROLLMENT_DATE, new Date().getTime());
    enrolledProfile.setProperty("position", "developer");
    enrolledProfile.setProperty("gender", "male");
    identity.setProfile(enrolledProfile);
    identityStorage.saveProfile(enrolledProfile);

    Profile noEnrollmentPossibleProfile = new Profile(noEnrollmentPossibleIdentity);
    noEnrollmentPossibleProfile.setProperty(Profile.FIRST_NAME, "FirstName8");
    noEnrollmentPossibleProfile.setProperty(Profile.LAST_NAME, "LastName8");
    noEnrollmentPossibleProfile.setProperty(Profile.FULL_NAME, "FirstName8 LastName8");
    noEnrollmentPossibleProfile.setProperty(Profile.LAST_LOGIN_TIME, new Date().getTime());
    noEnrollmentPossibleProfile.setProperty("position", "developer");
    noEnrollmentPossibleProfile.setProperty("gender", "male");
    identity.setProfile(noEnrollmentPossibleProfile);
    identityStorage.saveProfile(noEnrollmentPossibleProfile);

    assertEquals(8, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    // get internal users
    pf.setUserType("internal");

    assertEquals(7, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    
    pf.setConnected(true);
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    pf.setConnected(false);
    assertEquals(6, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    pf.setUserType(null);
    assertEquals(7, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));


    // set enrolled users
    pf.setEnrollmentStatus("enrolled");
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));

    // set notEnrolled users: the never invited, never connected accounts,
    // the external one included, as the Pending Users' Creation tab lists
    // them, its count and its rows from the same filter
    pf.setEnrollmentStatus("notEnrolled");
    assertEquals(6, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    List<String> notEnrolled = identityStorage.getIdentities(OrganizationIdentityProvider.NAME, SortBy.FULLNAME.getFieldName(), OrderBy.ASC.name(), true, null, false, "notEnrolled", 0, Integer.MAX_VALUE)
                                              .stream()
                                              .map(Identity::getRemoteId)
                                              .toList();
    assertEquals(6, notEnrolled.size());
    assertTrue(notEnrolled.contains("username6"));
    assertFalse(notEnrolled.contains("username7"));

    // set no possible enrollment users: connected and never invited, an
    // external account being no exception
    pf.setEnrollmentStatus("noEnrollmentPossible");
    assertEquals(0, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    assertEquals(0, identityStorage.getIdentities(OrganizationIdentityProvider.NAME, SortBy.FULLNAME.getFieldName(), OrderBy.ASC.name(), true, null, false, "noEnrollmentPossible", 0, Integer.MAX_VALUE).size());

    // whatever the connection: the one account that signed in without an
    // invitation, never the external one that did not sign in
    pf.setConnected(null);
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    List<String> noEnrollmentPossible = identityStorage.getIdentities(OrganizationIdentityProvider.NAME, SortBy.FULLNAME.getFieldName(), OrderBy.ASC.name(), true, null, null, "noEnrollmentPossible", 0, Integer.MAX_VALUE)
                                                       .stream()
                                                       .map(Identity::getRemoteId)
                                                       .toList();
    assertEquals(List.of("username8"), noEnrollmentPossible);

    // the Pending Users' Invitations tab: invited and never connected, its
    // rows as its count
    pf.setConnected(false);
    pf.setEnrollmentStatus("enrolled");
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", pf));
    List<String> invited = identityStorage.getIdentities(OrganizationIdentityProvider.NAME, SortBy.FULLNAME.getFieldName(), OrderBy.ASC.name(), true, null, false, "enrolled", 0, Integer.MAX_VALUE)
                                          .stream()
                                          .map(Identity::getRemoteId)
                                          .toList();
    assertEquals(List.of("username7"), invited);
  }

  /**
   * Tests {@link IdenityStorage#getIdentitiesByProfileFilterCount(String, ProfileFilter, int, int, boolean)}
   * 
   */
  public void testGetIdentitiesByProfileFilterAccessList() throws Exception {
    populateData();
    ProfileFilter pf = new ProfileFilter();
    
    List<Identity> identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, 20, false);
    assertEquals("Number of identities must be " + identities.size(), 5, identities.size());
    
    pf.setPosition("developer");
    pf.setName("FirstName");
    identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, 20, false);
    assertEquals("Number of identities must be " + identities.size(), 5, identities.size());
    
    try {
      identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, -1, 20, false);
    } catch (Exception ext) {
      assert false : "Can not get Identity by profile filter. " + ext ;
    } 
    
    try {
      identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, -1, false);
    } catch (Exception ext) {
      assert false : "Can not get Identity by profile filter. " + ext ;
    } 
    
    try {
      identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 30, 40, false);
    } catch (Exception ext) {
      assert false : "Can not get Identity by profile filter. " + ext ;
    }
    List<String> groupIds = new ArrayList<>();
    groupIds.add("/organization/employees");
    pf.setGroupIds(groupIds);
    identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, 20, false);
    assertEquals("Number of identities must be " + identities.size(), 5, identities.size());
  }

  /**
   * Tests {@link IdenityStorage#getIdentitiesByProfileFilter(String, ProfileFilter, int, int, boolean)}
   *
   */
  public void testGetIdentitiesByGroupsIdsAccessList() throws Exception {
    ProfileFilter pf = new ProfileFilter();
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, "test");
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, "test");
    profile.setProperty(Profile.LAST_NAME, "test");
    profile.setProperty(Profile.FULL_NAME, "test test");
    profile.setProperty(Profile.ENROLLMENT_DATE, new Date().getTime());
    identityStorage.saveProfile(profile);
    identity.setProfile(profile);
    List<String> groupIds = new ArrayList<>();
    groupIds.add("/organization/test");
    pf.setGroupIds(groupIds);

    List<Identity> identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, 20, false);
    assertEquals("Number of identities must be " + identities.size(), 1, identities.size());

    pf.setName("test");

    identities = identityStorage.getIdentitiesByProfileFilter("organization", pf, 0, 20, false);
    assertEquals("Number of identities must be " + identities.size(), 1, identities.size());
  }

  public void testGetIdentitiesByGroupIdAndMembershipType() throws Exception {
    String groupId = "/organization/mip237testgroup";
    String memberUserName = "mip237member";
    String managerUserName = "mip237manager";
    String outsiderUserName = "mip237outsider";

    Identity memberIdentity = createProfiledIdentity(memberUserName);
    Identity managerIdentity = createProfiledIdentity(managerUserName);
    Identity outsiderIdentity = createProfiledIdentity(outsiderUserName);

    seedUserPermission(Long.parseLong(memberIdentity.getId()), memberUserName, groupId, "member");
    seedUserPermission(Long.parseLong(managerIdentity.getId()), managerUserName, groupId, "manager");
    // outsiderIdentity intentionally has no SOC_USER_PERMISSION row for groupId.

    List<String> groupIds = new ArrayList<>();
    groupIds.add(groupId);

    // Any membership type: member + manager, NOT the outsider.
    List<Identity> anyTypeResult = identityStorage.getIdentities("organization",
                                                                 null,
                                                                 null,
                                                                 true,
                                                                 null,
                                                                 null,
                                                                 null,
                                                                 null,
                                                                 groupIds,
                                                                 null,
                                                                 0,
                                                                 20);
    List<String> anyTypeRemoteIds = anyTypeResult.stream().map(Identity::getRemoteId).collect(Collectors.toList());
    assertTrue("member must be included", anyTypeRemoteIds.contains(memberUserName));
    assertTrue("manager must be included", anyTypeRemoteIds.contains(managerUserName));
    assertFalse("outsider must be excluded", anyTypeRemoteIds.contains(outsiderUserName));

    ProfileFilter anyTypeFilter = new ProfileFilter();
    anyTypeFilter.setGroupIds(groupIds);
    assertEquals(2, identityStorage.getIdentitiesByProfileFilterCount("organization", anyTypeFilter));

    // Specific membership type: only the manager.
    List<Identity> managerOnlyResult = identityStorage.getIdentities("organization",
                                                                     null,
                                                                     null,
                                                                     true,
                                                                     null,
                                                                     null,
                                                                     null,
                                                                     null,
                                                                     groupIds,
                                                                     "manager",
                                                                     0,
                                                                     20);
    List<String> managerOnlyRemoteIds = managerOnlyResult.stream().map(Identity::getRemoteId).collect(Collectors.toList());
    assertTrue("manager must be included", managerOnlyRemoteIds.contains(managerUserName));
    assertFalse("member must be excluded when filtering by manager type", managerOnlyRemoteIds.contains(memberUserName));
    assertFalse("outsider must be excluded", managerOnlyRemoteIds.contains(outsiderUserName));

    ProfileFilter managerOnlyFilter = new ProfileFilter();
    managerOnlyFilter.setGroupIds(groupIds);
    managerOnlyFilter.setMembershipType("manager");
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", managerOnlyFilter));
  }

  public void testGetIdentitiesByGroupIdExcludingInheritedMemberships() throws Exception {
    String groupId = "/organization/mip237inheritedtestgroup";
    String directUserName = "mip237direct";
    String inheritedUserName = "mip237inherited";

    Identity directIdentity = createProfiledIdentity(directUserName);
    Identity inheritedIdentity = createProfiledIdentity(inheritedUserName);

    seedUserPermission(Long.parseLong(directIdentity.getId()), directUserName, groupId, "member", true);
    seedUserPermission(Long.parseLong(inheritedIdentity.getId()), inheritedUserName, groupId, "member", false);

    List<String> groupIds = new ArrayList<>();
    groupIds.add(groupId);

    // Default (includeInheritedMemberships=false): direct member only.
    List<Identity> directOnly = identityStorage.getIdentities("organization",
                                                               null,
                                                               null,
                                                               true,
                                                               null,
                                                               null,
                                                               null,
                                                               null,
                                                               groupIds,
                                                               null,
                                                               0,
                                                               20);
    List<String> directOnlyRemoteIds = directOnly.stream().map(Identity::getRemoteId).collect(Collectors.toList());
    assertTrue("direct member must be included", directOnlyRemoteIds.contains(directUserName));
    assertFalse("inherited member must be excluded by default", directOnlyRemoteIds.contains(inheritedUserName));

    ProfileFilter directOnlyFilter = new ProfileFilter();
    directOnlyFilter.setGroupIds(groupIds);
    assertEquals(1, identityStorage.getIdentitiesByProfileFilterCount("organization", directOnlyFilter));

    // Explicit includeInheritedMemberships=true: both direct and inherited members.
    List<Identity> includingInherited = identityStorage.getIdentities("organization",
                                                                       null,
                                                                       null,
                                                                       true,
                                                                       null,
                                                                       null,
                                                                       null,
                                                                       null,
                                                                       groupIds,
                                                                       null,
                                                                       true,
                                                                       0,
                                                                       20);
    List<String> includingInheritedRemoteIds = includingInherited.stream().map(Identity::getRemoteId).collect(Collectors.toList());
    assertTrue("direct member must be included", includingInheritedRemoteIds.contains(directUserName));
    assertTrue("inherited member must be included when explicitly requested",
              includingInheritedRemoteIds.contains(inheritedUserName));

    ProfileFilter includingInheritedFilter = new ProfileFilter();
    includingInheritedFilter.setGroupIds(groupIds);
    includingInheritedFilter.setIncludeInheritedMemberships(true);
    assertEquals(2, identityStorage.getIdentitiesByProfileFilterCount("organization", includingInheritedFilter));
  }

  /**
   * Tests {@link IdentityStorage#countUsersByGroupIds(List)}: for each group,
   * the number the users list counts for it, the members of its nested groups
   * included, with one query for all the groups
   */
  public void testCountUsersByGroupIds() throws Exception {
    Identity direct = createProfiledIdentity("countdirect");
    Identity inherited = createProfiledIdentity("countinherited");
    Identity disabled = createProfiledIdentity("countdisabled");
    Identity deleted = createProfiledIdentity("countdeleted");
    Identity external = createProfiledIdentity("countexternal");
    external.getProfile().setProperty("external", "true");
    identityStorage.saveProfile(external.getProfile());
    seedUserPermission(Long.parseLong(external.getId()), "countexternal", "/count/one", "member");
    seedUserPermission(Long.parseLong(direct.getId()), "countdirect", "/count/one", "member");
    seedUserPermission(Long.parseLong(direct.getId()), "countdirect", "/count/one", "manager");
    seedUserPermission(Long.parseLong(direct.getId()), "countdirect", "/count/two", "member");
    seedUserPermission(Long.parseLong(inherited.getId()), "countinherited", "/count/one", "member", false);
    seedUserPermission(Long.parseLong(disabled.getId()), "countdisabled", "/count/two", "member");
    seedUserPermission(Long.parseLong(deleted.getId()), "countdeleted", "/count/two", "member");
    seedUserPermission(Long.parseLong(disabled.getId()), "countdisabled", "/count/off", "member");
    // A space named as the disabled user isn't counted for them
    Identity space = new Identity(SpaceIdentityProvider.NAME, "countdisabled");
    identityStorage.saveIdentity(space);
    tearDownIdentityList.add(space);
    identityStorage.processEnabledIdentity(disabled, false);
    identityStorage.deleteIdentity(deleted);

    List<String> groupIds = List.of("/count/one", "/count/two", "/count/off", "/count/none");
    Map<String, Long> counts = identityStorage.countUsersByGroupIds(groupIds);

    assertEquals(Map.of("/count/one", 3L, "/count/two", 1L), counts);
    assertEquals(counts, getService(IdentityManager.class).countUsersByGroupIds(groupIds));
    for (String groupId : groupIds) {
      // The filter of the users list, whose size the table showed
      ProfileFilter filter = new ProfileFilter();
      filter.setName("");
      filter.setUserType("");
      filter.setGroupIds(List.of(groupId));
      filter.setIncludeInheritedMemberships(true);
      assertEquals(groupId,
                   identityStorage.getIdentitiesByProfileFilterCount("organization", filter),
                   counts.getOrDefault(groupId, 0L).intValue());
    }
    assertEquals(Collections.emptyMap(), identityStorage.countUsersByGroupIds(Collections.emptyList()));
  }

  private Identity createProfiledIdentity(String userName) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, userName);
    profile.setProperty(Profile.LAST_NAME, userName);
    profile.setProperty(Profile.FULL_NAME, userName);
    identityStorage.saveProfile(profile);
    identity.setProfile(profile);
    return identity;
  }

  private void seedUserPermission(long identityId, String userName, String groupId, String membershipType) {
    seedUserPermission(identityId, userName, groupId, membershipType, true);
  }

  private void seedUserPermission(long identityId, String userName, String groupId, String membershipType, boolean direct) {
    UserPermissionEntity entity = new UserPermissionEntity();
    entity.setIdentityId(identityId);
    entity.setUserName(userName);
    entity.setGroupId(groupId);
    entity.setMembershipType(membershipType);
    entity.setInherited(!direct);
    EntityManagerService entityManagerService = getService(EntityManagerService.class);
    EntityManager entityManager = entityManagerService.getEntityManager();
    entityManager.getTransaction().begin();
    entityManager.persist(entity);
    entityManager.getTransaction().commit();
  }

  /**
   * Tests {@link IdenityStorage#findIdentityByProfileFilterCount(String, ProfileFilter)}
   * 
   */
  public void testUpdateIdentity() throws Exception {
    String providerId = OrganizationIdentityProvider.NAME;
    String newProviderId = "space";
    String userName = "userIdentity1";
    Identity identity = populateIdentity(userName, true);
    assertNotNull("Identity must not be null", identity);
    assertEquals("Identity status must be " + identity.isDeleted(), false, identity.isDeleted());
    identity.setDeleted(true);
    identityStorage.updateIdentity(identity);
    Identity updatedIdentity = identityStorage.findIdentity(providerId, userName);
    assertEquals("Identity status must be " + updatedIdentity.isDeleted(), true, updatedIdentity.isDeleted());
    identity.setProviderId(newProviderId);
    identity.setDeleted(false);
    identityStorage.updateIdentity(identity);
    updatedIdentity = identityStorage.findIdentity(newProviderId, userName);
    tearDownIdentityList.add(updatedIdentity);
    assertEquals("Identity status must be " + updatedIdentity.isDeleted(), false, updatedIdentity.isDeleted());
    assertEquals("Identity provider id must be " + updatedIdentity.getProviderId(), newProviderId, updatedIdentity.getProviderId());
  }
  
  /**
   *  Tests {@link IdenityStorage#getIdentitiesCount(String)}
   */
  public void testGetIdentitiesCount() throws Exception {
    int numberUser = 10;
    int numberDisableUser = 5;
    // create user
    List<Identity> identities = new ArrayList<Identity>();
    for (int i = 0; i < numberUser; i++) {
      Identity identity = new Identity(OrganizationIdentityProvider.NAME, "user" + i);
      identityStorage.saveIdentity(identity);
      identities.add(identity);
      tearDownIdentityList.add(identity);
    }
    assertEquals(10, identityStorage.getIdentitiesCount(OrganizationIdentityProvider.NAME));
    // disable users
    for (int i = 0; i < numberDisableUser; i++) {
      Identity identity = identities.get(i);
      identityStorage.processEnabledIdentity(identity, false);
    }
    assertEquals(numberUser - numberDisableUser, identityStorage.getIdentitiesCount(OrganizationIdentityProvider.NAME));
  }

  public void testGetSpaceMemberByProfileFilter() throws Exception {
    populateData();
    populateSpaceData();
    populateUser("username4");
    populateUser("username1");
    populateUser("username5");
    populateUser("username6");

    Space space = new Space();
    space.setDisplayName("my space");
    space.setPrettyName(space.getDisplayName());
    space.setRegistration(Space.OPEN);
    space.setDescription("add new space ");
    space.setVisibility(Space.PUBLIC);
    space.setGroupId(SpaceUtils.createGroup(space.getPrettyName(), "username4"));
    space.setUrl(space.getPrettyName());
    String[] managers = new String[] {};
    String[] members = new String[] {"username1", "username2", "username3", "abc", "acb", "bac", "bca", "cab", "cba"};
    String[] invitedUsers = new String[] {"username5"};
    String[] pendingUsers = new String[] {"username6"};
    space.setInvitedUsers(invitedUsers);
    space.setPendingUsers(pendingUsers);
    space.setManagers(managers);
    space.setMembers(members);

    spaceStorage.saveSpace(space, true);
    tearDownSpaceList.add(space);
    
    ProfileFilter profileFilter = new ProfileFilter();
    ProfileFilter firstProfileFilter = new ProfileFilter();

    assertThrows(IllegalStateException.class,
      () -> identityStorage.getSpaceMemberIdentitiesByProfileFilter(new Space(), profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9));

    assertThrows(IllegalArgumentException.class,
      () -> identityStorage.countSpaceMemberIdentitiesByProfileFilter(null, firstProfileFilter, SpaceMemberFilterListAccess.Type.MEMBER));
    // Test on first character field choice
    profileFilter.setSorting(new Sorting(SortBy.FULLNAME, Sorting.OrderBy.ASC));
    List<Identity> identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(9, identities.size());
    assertEquals("First member in list should be 'abc'", "abc", identities.get(0).getRemoteId());
    assertEquals("Second member in list should be 'acb'", "acb", identities.get(1).getRemoteId());
    // reset first character field name to default

    // Test on Sort direction
    profileFilter.setSorting(new Sorting(Sorting.SortBy.FIRSTNAME, Sorting.OrderBy.DESC));
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(9, identities.size());
    assertEquals("First member in list should be 'username3'", "username3", identities.get(0).getRemoteId());
    assertEquals("Second member in list should be 'username2'", "username2", identities.get(1).getRemoteId());

    // Test by combining Sort direction, field and first character
    profileFilter.setSorting(new Sorting(Sorting.SortBy.LASTNAME, Sorting.OrderBy.DESC));
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(9, identities.size());
    assertEquals("First member in list should be 'username3'", "username3", identities.get(0).getRemoteId());
    assertEquals("Second member in list should be 'username2'", "username2", identities.get(1).getRemoteId());

    profileFilter.setSorting(new Sorting(Sorting.SortBy.LASTNAME, Sorting.OrderBy.ASC));
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(9, identities.size());
    assertEquals("First member in list should be 'cba'", "cba", identities.get(0).getRemoteId());
    assertEquals("Second member in list should be 'bca'", "bca", identities.get(1).getRemoteId());

    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, firstProfileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 2);
    assertEquals(2, identities.size());

    Identity username1Identity = identityManager.getOrCreateUserIdentity("username1");
    tearDownIdentityList.add(username1Identity);
    tearDownIdentityList.add(identityManager.getOrCreateUserIdentity("username4"));
    firstProfileFilter.setViewerIdentity(username1Identity);
    assertEquals(8, identityStorage.countSpaceMemberIdentitiesByProfileFilter(space, firstProfileFilter, SpaceMemberFilterListAccess.Type.MEMBER));

    addUserToGroupWithMembership("username4", space.getGroupId(), MembershipTypeHandler.ANY_MEMBERSHIP_TYPE);
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.MANAGER, 0, 10);
    assertEquals(1, identities.size());

    assertEquals(1, identityStorage.countSpaceMemberIdentitiesByProfileFilter(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.INVITED));
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.INVITED, 0, 10);
    assertEquals(1, identities.size());

    assertEquals(1, identityStorage.countSpaceMemberIdentitiesByProfileFilter(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.PENDING));
    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.PENDING, 0, 10);
    assertEquals(1, identities.size());
  }

  public void testGetDisabledSpaceMembers() throws Exception {
    for(int i = 0; i < 7; i++) {
      populateUser("username" + i);
    }
    restartTransaction();

    Space space = new Space();
    space.setDisplayName("my space");
    space.setPrettyName(space.getDisplayName());
    space.setRegistration(Space.OPEN);
    space.setDescription("add new space ");
    space.setVisibility(Space.PUBLIC);
    space.setGroupId(SpaceUtils.createGroup(space.getPrettyName(), "username4"));
    space.setUrl(space.getPrettyName());
    String[] managers = new String[]{"username1", "username2"};
    String[] members = new String[]{"username0", "username1", "username2", "username3", "username4"};
    String[] invitedUsers = new String[]{"username5"};
    String[] pendingUsers = new String[]{"username6"};
    space.setInvitedUsers(invitedUsers);
    space.setPendingUsers(pendingUsers);
    space.setManagers(managers);
    space.setMembers(members);

    spaceStorage.saveSpace(space, true);
    tearDownSpaceList.add(space);

    ProfileFilter profileFilter = new ProfileFilter();

    List<Identity> identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(5, identities.size());

    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MANAGER, 0, 9);
    assertEquals(2, identities.size());

    identityManager.processEnabledIdentity("username2", false);
    // Clear space cache, this is done by a listener, we simulate its behavior here
    cachedSpaceStorage.clearSpaceCached(space.getId());

    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MEMBER, 0, 9);
    assertEquals(4, identities.size());

    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.MANAGER, 0, 9);
    assertEquals(1, identities.size());

    identities = identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, profileFilter, SpaceMemberFilterListAccess.Type.DISABLED, 0, 9);
    assertEquals(1, identities.size());
  }

    public void testGetAvatarInputStreamById() throws Exception {
    InputStream inputStream = getClass().getResourceAsStream("/eXo-Social.png");
    AvatarAttachment avatarAttachment = new AvatarAttachment(null, "avatar", "png", inputStream, System.currentTimeMillis());

    /*
      test on identity with @OrganizationIdentityProvider.NAME as providerId.
     */
    String userName = "userIdentity2";
    Identity identity = populateIdentity(userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    // within this instruction the profile is created implicitly and it does have a default avatar
    String identityId = identity.getId();
    assertNotNull(identityId);
    InputStream stream = identityStorage.getAvatarInputStreamById(identity);
    assertNotNull(stream);

    FileItem avatarFile = identityStorage.getAvatarFile(identity);
    assertNotNull(avatarFile);

    assertNotNull(avatarFile.getFileInfo().getId());
    assertEquals(EntityConverterUtils.DEFAULT_AVATAR, avatarFile.getFileInfo().getName());

    Profile profile = new Profile(identity);
    profile.setProperty(Profile.AVATAR, avatarAttachment);
    identityStorage.updateIdentity(identity);
    identityStorage.saveProfile(profile);
    profile = identityStorage.loadProfile(profile);
    // we load the profile to check if the avatar is well attached to it, as well as @Profile.avatarLastUpdated value
    Long avatarLastUpdated = profile.getAvatarLastUpdated();
    assertNotNull(avatarLastUpdated);
    assertFalse(profile.isDefaultAvatar());

    restartTransaction();
    //Wait a bit before updating the avatar to make sure the avatarLastUpdated is changed
    sleep(10);

    // we re-attach the the avatar to the profile to be sure that @Profile.avatarLastUpdated value is updated
    profile.setProperty(Profile.AVATAR, avatarAttachment);
    identityStorage.updateProfile(profile);
    restartTransaction();
    sleep(10);

    profile = identityStorage.loadProfile(profile);
    Long avatarLastUpdated1 = profile.getAvatarLastUpdated();
    assertNotNull(avatarLastUpdated1);
    assertTrue(avatarLastUpdated1 > avatarLastUpdated);

    stream = identityStorage.getAvatarInputStreamById(identity);
    assertNotNull(stream);
    
    /*
      test on identity with @SpaceIdentityProvider.NAME as providerId.
     */
    Space space = this.getSpaceInstance(1);
    spaceStorage.saveSpace(space, true);
    String remoteId = space.getPrettyName();
    assertNotNull(remoteId);
    identity = new Identity(SpaceIdentityProvider.NAME, remoteId);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    assertNotNull(identity.getId());
    assertNotNull(identity.getRemoteId());
    stream = identityStorage.getAvatarInputStreamById(identity);
    // the space does not have an avatar
    assertNotNull(stream);
    // we set the avatar to the space
    space.setAvatarAttachment(avatarAttachment);
    spaceStorage.saveSpace(space, false);
    space = spaceStorage.getSpaceByPrettyName(remoteId);
    
    identity = new Identity(SpaceIdentityProvider.NAME, space.getPrettyName());
    profile = new Profile(identity);
    // we set the avatar to the corresponding space profile
    profile.setProperty(Profile.AVATAR, avatarAttachment);
    identityStorage.saveIdentity(identity);
    identityStorage.saveProfile(profile);
    restartTransaction();

    profile = identityStorage.loadProfile(profile);
    avatarLastUpdated = profile.getAvatarLastUpdated();
    assertNotNull(avatarLastUpdated);

    restartTransaction();

    //Wait a bit before updating the avatar to make sure the avatarLastUpdated is changed
    sleep(10);

    profile.setProperty(Profile.AVATAR, avatarAttachment);
    identityStorage.updateProfile(profile);
    profile = identityStorage.loadProfile(profile);
    avatarLastUpdated1 = profile.getAvatarLastUpdated();
    assertNotNull(avatarLastUpdated1);
    assertNotSame(avatarLastUpdated1, avatarLastUpdated);
    // we check that the  @Profile.avatarLastUpdated is updated with greater value
    assertTrue(avatarLastUpdated1 > avatarLastUpdated);
    
    tearDownIdentityList.add(identity);
    stream = identityStorage.getAvatarInputStreamById(identity);
    assertNotNull(stream);
  }

  public void testIdentityDefaultAvatar() throws Exception {
    String userName = "userIdentity2";
    Identity identity = populateIdentity(userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    String identityId = identity.getId();
    assertNotNull(identityId);

    FileItem avatarFile = identityStorage.getAvatarFile(identity);

    Profile profile = new Profile(identity);
    profile = identityStorage.loadProfile(profile);
    assertNotNull(avatarFile);
    assertNotNull(avatarFile.getFileInfo().getId());
    assertEquals(EntityConverterUtils.DEFAULT_AVATAR, avatarFile.getFileInfo().getName());
    assertTrue(profile.isDefaultAvatar());
  }

  public void testGetAvatarFileInfo() throws Exception {
    Identity identity = populateIdentity("avatarFileInfoUser", true);

    ExoCache<IdentityKey, Long> avatarIds = getService(SocialStorageCacheService.class).getProfileAvatarCache();
    avatarIds.remove(new IdentityKey(identity.getId()));

    // the default picture is created at the first read, once
    FileInfo defaultAvatar = identityStorage.getAvatarFileInfo(identity);
    assertNotNull(defaultAvatar);
    assertEquals(EntityConverterUtils.DEFAULT_AVATAR, defaultAvatar.getName());
    // the id of the file is kept in the cache of ids
    assertEquals(defaultAvatar.getId(), avatarIds.get(new IdentityKey(identity.getId())));
    assertEquals(defaultAvatar.getId(), identityStorage.getAvatarFileInfo(identity).getId());
    assertEquals(defaultAvatar.getId(), identityStorage.getAvatarFile(identity).getFileInfo().getId());
    restartTransaction();

    // a new picture is written into the same file: its description changes
    Profile profile = identityStorage.loadProfile(new Profile(identity));
    profile.setProperty(Profile.AVATAR,
                        new AvatarAttachment(null,
                                             "newAvatar.png",
                                             "image/png",
                                             getClass().getResourceAsStream("/eXo-Social.png"),
                                             System.currentTimeMillis()));
    identityStorage.updateProfile(profile);
    restartTransaction();

    FileInfo newPicture = identityStorage.getAvatarFileInfo(identity);
    assertEquals(defaultAvatar.getId(), newPicture.getId());
    assertEquals("newAvatar.png", newPicture.getName());
    assertNotEquals(defaultAvatar.getChecksum(), newPicture.getChecksum());

    // a profile saved without any picture deletes the file: the next read creates
    // the default one and answers its id, not the cached one
    profile = identityStorage.loadProfile(new Profile(identity));
    profile.setAvatarUrl(null);
    identityStorage.updateProfile(profile);
    restartTransaction();

    FileInfo newAvatar = identityStorage.getAvatarFileInfo(identity);
    assertNotNull(newAvatar);
    assertEquals(EntityConverterUtils.DEFAULT_AVATAR, newAvatar.getName());
    assertNotEquals(defaultAvatar.getId(), newAvatar.getId());

    // a deleted file has no description, as it has no file item
    getService(FileService.class).deleteFile(newAvatar.getId());
    restartTransaction();
    assertNull(identityStorage.getAvatarFileInfo(identity));
    assertNull(identityStorage.getAvatarFile(identity));
  }

  public void testGroupIdentityDefaultAvatar() throws Exception {
    // We check that any identities other than user or space identity shouldn't have
    // a generated default avatar
    Identity groupIdentity = new Identity("group", "testGroup");
    identityStorage.saveIdentity(groupIdentity);
    Profile groupProfile = new Profile(groupIdentity);
    identityStorage.saveProfile(groupProfile);
    groupIdentity.setProfile(groupProfile);
    tearDownIdentityList.add(groupIdentity);
    String groupIdentityId = groupIdentity.getId();
    assertNotNull(groupIdentityId);

    FileItem groupAvatarFile = identityStorage.getAvatarFile(groupIdentity);
    assertNull(groupAvatarFile);
    assertNull(identityStorage.getAvatarFileInfo(groupIdentity));
  }

  public void testIdentityDefaultAvatarWhenRenameUserFirstName() throws Exception {
    String userName = "userIdentity2";
    Identity identity = populateIdentity(userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    String identityId = identity.getId();
    assertNotNull(identityId);

    FileItem avatarFile = identityStorage.getAvatarFile(identity);
    Profile profile = new Profile(identity);
    profile = identityStorage.loadProfile(profile);
    assertEquals(EntityConverterUtils.DEFAULT_AVATAR, avatarFile.getFileInfo().getName());
    assertTrue(profile.isDefaultAvatar());

    Long avatarFileId = avatarFile.getFileInfo().getId();
    assertNotNull(avatarFileId);

    profile.setProperty(Profile.FIRST_NAME, "alice");
    identityStorage.saveProfile(profile);
    restartTransaction();

    avatarFile = identityStorage.getAvatarFile(identity);
    assertNotNull(avatarFile);

    Long updatedAvatarFileId = avatarFile.getFileInfo().getId();
    assertNotNull(updatedAvatarFileId);

    assertNotEquals(avatarFileId, updatedAvatarFileId);
  }

  public void testGetBannerInputStreamById() throws Exception {
    InputStream inputStream = getClass().getResourceAsStream("/eXo-Social.png");
    BannerAttachment bannerAttachment = new BannerAttachment(null, "banner", "png", inputStream, System.currentTimeMillis());

    /*
      test on identity with @OrganizationIdentityProvider.NAME as providerId.
     */
    String userName = "userIdentity3";
    Identity identity = populateIdentity(userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    // within this instruction the profile is created implicitly and it does not have an banner
    String identityId = identity.getId();
    assertNotNull(identityId);
    InputStream stream = identityStorage.getBannerInputStreamById(identity);
    assertNull(stream);

    //Wait a bit before updating the avatar to make sure the bannerLastUpdated is changed
    sleep(10);

    Profile profile = new Profile(identity);
    profile.setProperty(Profile.BANNER, bannerAttachment);
    identityStorage.updateIdentity(identity);
    identityStorage.saveProfile(profile);
    profile = identityStorage.loadProfile(profile);
    // we load the profile to check if the banner is well attached to it, as well as @Profile.bannerLastUpdated value
    Long bannerLastUpdated = profile.getBannerLastUpdated();
    assertNotNull(bannerLastUpdated);

    restartTransaction();

    // we re-attach the the banner to the profile to be sure that @Profile.bannerLastUpdated value is updated
    profile.setProperty(Profile.BANNER, bannerAttachment);
    // Wait 10 ms before committing to make sure that the bannerLastUpdated is changed
    sleep(10);
    identityStorage.updateProfile(profile);
    profile = identityStorage.loadProfile(profile);
    Long bannerLastUpdated1 = profile.getBannerLastUpdated();
    assertNotNull(bannerLastUpdated1);
    assertNotSame(bannerLastUpdated1, bannerLastUpdated);
    assertTrue(bannerLastUpdated1 > bannerLastUpdated);

    stream = identityStorage.getBannerInputStreamById(identity);
    assertNotNull(stream);

    /*
      test on identity with @SpaceIdentityProvider.NAME as providerId.
     */
    Space space = this.getSpaceInstance(1);
    spaceStorage.saveSpace(space, true);
    String remoteId = space.getPrettyName();
    assertNotNull(remoteId);
    identity = new Identity(SpaceIdentityProvider.NAME, remoteId);
    identityStorage.saveIdentity(identity);
    assertNotNull(identity.getId());
    assertNotNull(identity.getRemoteId());
    stream = identityStorage.getBannerInputStreamById(identity);
    // the space does not have an banner
    assertNull(stream);
    // we set the banner to the space
    space.setBannerAttachment(bannerAttachment);
    spaceStorage.saveSpace(space, false);
    space = spaceStorage.getSpaceByPrettyName(remoteId);

    identity = new Identity(SpaceIdentityProvider.NAME, space.getPrettyName());
    profile = new Profile(identity);
    // we set the banner to the corresponding space profile
    profile.setProperty(Profile.BANNER, bannerAttachment);
    identityStorage.saveIdentity(identity);
    identityStorage.saveProfile(profile);
    profile = identityStorage.loadProfile(profile);
    bannerLastUpdated = profile.getBannerLastUpdated();
    assertNotNull(bannerLastUpdated);

    restartTransaction();

    //Wait a bit before updating the avatar to make sure the bannerLastUpdated is changed
    sleep(10);

    profile.setProperty(Profile.BANNER, bannerAttachment);
    identityStorage.updateProfile(profile);
    profile = identityStorage.loadProfile(profile);
    bannerLastUpdated1 = profile.getBannerLastUpdated();
    assertNotNull(bannerLastUpdated1);
    assertNotSame(bannerLastUpdated1, bannerLastUpdated);
    // we check that the  @Profile.bannerLastUpdated is updated with greater value
    assertTrue(bannerLastUpdated1 > bannerLastUpdated);

    tearDownIdentityList.add(identity);
    stream = identityStorage.getBannerInputStreamById(identity);
    assertNotNull(stream);
  }

  public void testUpdateProfile() throws Exception {
    String userName = "userIdentity4";
    Identity identity = populateIdentity(userName);
    identityStorage.saveIdentity(identity);
    tearDownIdentityList.add(identity);

    Profile profile = identity.getProfile();
    profile.setProperty(Profile.GENDER, "male");
    profile.setProperty(Profile.POSITION, "developer");
    identityStorage.updateProfile(profile);

    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName);
    assertNotNull(identity);
    assertNotNull(identity.getProfile());
    assertEquals("male", identity.getProfile().getGender());
    assertEquals("developer", identity.getProfile().getPosition());

    profile.removeProperty(Profile.POSITION);
    identityStorage.updateProfile(profile);

    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName);
    assertNotNull(identity);
    assertNotNull(identity.getProfile());
    assertEquals("male", identity.getProfile().getGender());
    assertNull(identity.getProfile().getPosition());

    profile.setProperty("multi-field", new ArrayList<>(List.of(Map.of("value", "new field"))));
    identityStorage.updateProfile(profile);

    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName);
    assertNotNull(identity);
    assertNotNull(identity.getProfile());
    assertNotNull(identity.getProfile().getProperty("multi-field"));
    assertTrue(identity.getProfile().getProperty("multi-field") instanceof ArrayList<?>);
    assertEquals(List.of(Map.of("value", "new field")), identity.getProfile().getProperty("multi-field"));

    profile.removeProperty("multi-field");
    identityStorage.updateProfile(profile);

    identity = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, userName);
    assertNotNull(identity);
    assertNotNull(identity.getProfile());
    assertNull(identity.getProfile().getProperty("multi-field"));
  }

  /**
   * Populate one identity with remoteId.
   * 
   * @param remoteId
   * @return
   */
  private Identity populateIdentity(String remoteId) {
    return populateIdentity(remoteId, false);
  }

  /**
   * Populates one identity with remoteId.
   *
   * @param remoteId
   * @param addedToTearDown
   * @return
   */
  private Identity populateIdentity(String remoteId, boolean addedToTearDown) {
    String providerId = "organization";
    Identity identity = new Identity(providerId, remoteId);
    identityStorage.saveIdentity(identity);

    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, remoteId);
    profile.setProperty(Profile.LAST_NAME, "gtn");
    profile.setProperty(Profile.FULL_NAME, remoteId + " " +  "gtn");
    profile.setProperty(Profile.POSITION, "developer");
    profile.setProperty(Profile.GENDER, "male");
    identityStorage.saveProfile(profile);

    identity.setProfile(profile);
    if (addedToTearDown) {
      tearDownIdentityList.add(identity);
    }
    return identity;
  }
  
  private void populateData() {
    populateData(5);
  }
  
  private void populateData(int number) {
    String providerId = "organization";
    for (int i = 0; i < number; i++) {
      String remoteId = "username" + i;
      Identity identity = new Identity(providerId, remoteId);
      identityStorage.saveIdentity(identity);
      tearDownIdentityList.add(identity);

      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, "FirstName" + i);
      profile.setProperty(Profile.LAST_NAME, "LastName" + i);
      profile.setProperty(Profile.FULL_NAME, "FirstName" + i + " " +  "LastName" + i);
      profile.setProperty("position", "developer");
      profile.setProperty("gender", "male");
      identity.setProfile(profile);
      identityStorage.saveProfile(profile);
    }
  }

  private void populateSpaceData() {
    String providerId = "organization";
    String[] spaceMembers = new String[] {"ABC", "ACB", "BAC", "BCA", "CAB", "CBA"};
    for (String member: spaceMembers) {
      String remoteId = member.toLowerCase();
      Identity identity = new Identity(providerId, remoteId);
      identityStorage.saveIdentity(identity);
      StringBuilder sb = new StringBuilder(member).reverse();
      String lastName = sb.toString();

      Profile profile = new Profile(identity);
      profile.setProperty(Profile.FIRST_NAME, member);
      profile.setProperty(Profile.LAST_NAME, lastName);
      profile.setProperty(Profile.FULL_NAME, member + " " + lastName);
      profile.setProperty("position", "developer");
      profile.setProperty("gender", "male");
      identity.setProfile(profile);
      tearDownIdentityList.add(identity);
      identityStorage.saveProfile(profile);
    }
  }
  
  private User populateUser(String name) {
    OrganizationService os = SpaceUtils.getOrganizationService();
    User user = os.getUserHandler().createUserInstance(name);
    user.setFirstName(name);
    user.setLastName(name);
    try {
      os.getUserHandler().createUser(user, true);
    } catch (Exception e) {
      return null;
    }
    return user;
  }
  
  /**
   * Gets an instance of Space.
   *
   * @param number
   * @return an instance of space
   */
  private Space getSpaceInstance(int number) {
    Space space = new Space();
    space.setDisplayName("my space " + number);
    space.setPrettyName(space.getDisplayName());
    space.setRegistration(Space.OPEN);
    space.setDescription("add new space " + number);
    space.setVisibility(Space.PUBLIC);
    space.setGroupId("/spaces/space" + number);
    String[] managers = new String[] {"demo", "tom"};
    String[] members = new String[] {"raul", "ghost", "dragon"};
    String[] invitedUsers = new String[] {"register1", "mary"};
    String[] pendingUsers = new String[] {"jame", "paul", "hacker"};
    space.setInvitedUsers(invitedUsers);
    space.setPendingUsers(pendingUsers);
    space.setManagers(managers);
    space.setMembers(members);
    space.setUrl(space.getPrettyName());
    return space;
  }

  @SneakyThrows
  private static void addUserToGroupWithMembership(String remoteId, String groupId, String membership) {
    OrganizationService organizationService = SpaceUtils.getOrganizationService();
    MembershipHandler membershipHandler = organizationService.getMembershipHandler();
    Membership found = membershipHandler.findMembershipByUserGroupAndType(remoteId, groupId, membership);
    if (found == null) {
      User user = organizationService.getUserHandler().findUserByName(remoteId);
      MembershipType membershipType = organizationService.getMembershipTypeHandler().findMembershipType(membership);
      GroupHandler groupHandler = organizationService.getGroupHandler();
      Group existingGroup = groupHandler.findGroupById(groupId);
      membershipHandler.linkMembership(user, existingGroup, membershipType, true);
    }
  }

  private void assertSorted(String remoteIdPrefix, String fieldName, List<Identity> result) {
    List<String> identitiesList = result.stream().map(identity -> identity.getProfile().getProperty(fieldName).toString()).collect(Collectors.toList());
    Iterator<String> iterator = identitiesList.iterator();
    while (iterator.hasNext()) {
      String username = (String) iterator.next();
      if (!username.startsWith(remoteIdPrefix)) {
        iterator.remove();
      }
    }
    List<String> identitiesListBackup = new ArrayList<>(identitiesList);
    Collections.sort(identitiesList);
    assertEquals("List '" + identitiesList + "' is not sorted", identitiesList, identitiesListBackup);
  }


  /**
   * The page of a space's members, compared with what the former rule answers:
   * the usernames of the status read at once, then filtered, sorted and paged.
   * Users of the same sort value are compared in their creation order. The
   * usernames of the ties run the other way.
   */
  public void testSpaceMembersPageKeepsTheFormerMembersAndOrder() throws Exception {
    createPageMember("page-zoe", "Ann", "Smith");
    createPageMember("page-abe", "ann", "smith");
    Identity bob = createPageMember("page-bob", "Bob", "Adams");
    Identity carl = createPageMember("page-carl", "Carl", "Zimmer");
    createPageMember("page-nolast", "Dan", null);
    createPageMember("page-manager", "Eve", "Baker");
    createPageMember("page-redactor", "Fay", "Cole");
    createPageMember("page-publisher", "Guy", "Dunn");
    createPageMember("page-invited1", "Hal", "Ford");
    createPageMember("page-invited2", "Ida", "Egan");
    createPageMember("page-pending1", "Jan", "Hunt");
    createPageMember("page-pending2", "Kim", "Gray");
    Identity disabled = createPageMember("page-disabled", "Lee", "Moss");
    Identity disabledToo = createPageMember("page-disabled2", "Max", "Lane");
    Identity deleted = createPageMember("page-deleted", "Ned", "Young");
    identityStorage.deleteIdentity(deleted);
    Identity gone = createPageMember("page-gone", "Oda", "North");
    identityStorage.deleteIdentity(gone);

    // A space named as a member's username, with the same names as this member
    Identity spaceNamedAsMember = new Identity(SpaceIdentityProvider.NAME, "page-bob");
    identityStorage.saveIdentity(spaceNamedAsMember);
    saveNames(spaceNamedAsMember, "Bob", "Adams");

    Space space = createPageSpace("pagespace",
                                  new String[] { "page-zoe", "page-abe", "page-bob", "page-carl", "page-nolast", "page-disabled",
                                      "page-deleted", "page-gone", "page-ghost" },
                                  new String[] { "page-manager", "page-disabled" });
    space.setRedactors(new String[] { "page-redactor" });
    space.setPublishers(new String[] { "page-publisher", "page-disabled2" });
    space.setInvitedUsers(new String[] { "page-invited1", "page-invited2" });
    space.setPendingUsers(new String[] { "page-pending1", "page-pending2" });
    spaceStorage.saveSpace(space, false);
    Identity disabledNoLast = createPageMember("page-disabled-nolast", "Ora", null);
    Space single = createPageSpace("singlespace", new String[] { "page-nolast", "page-disabled-nolast" }, new String[] {});
    identityStorage.processEnabledIdentity(disabled, false);
    identityStorage.processEnabledIdentity(disabledToo, false);
    identityStorage.processEnabledIdentity(gone, false);
    identityStorage.processEnabledIdentity(disabledNoLast, false);
    restartTransaction();

    try {
      assertEquals(List.of("page-bob", "page-zoe", "page-abe", "page-deleted", "page-carl"),
                   spaceMembersPage(space, sortedFilter(SortBy.LASTNAME, OrderBy.ASC), SpaceMemberFilterListAccess.Type.MEMBER, 0, 20));
      assertEquals(List.of("page-carl", "page-deleted", "page-zoe", "page-abe", "page-bob"),
                   spaceMembersPage(space, sortedFilter(SortBy.LASTNAME, OrderBy.DESC), SpaceMemberFilterListAccess.Type.MEMBER, 0, 20));
      assertEquals(List.of("page-nolast"),
                   spaceMembersPage(single, sortedFilter(SortBy.LASTNAME, OrderBy.ASC), SpaceMemberFilterListAccess.Type.MEMBER, 0, 20));

      assertEquals(List.of("page-disabled-nolast"),
                   spaceMembersPage(single,
                                    sortedFilter(SortBy.LASTNAME, OrderBy.ASC),
                                    SpaceMemberFilterListAccess.Type.DISABLED,
                                    0,
                                    20));

      List<ProfileFilter> filters = new ArrayList<>();
      filters.add(new ProfileFilter());
      for (SortBy sortBy : List.of(SortBy.FIRSTNAME, SortBy.LASTNAME, SortBy.FULLNAME)) {
        for (OrderBy orderBy : OrderBy.values()) {
          filters.add(sortedFilter(sortBy, orderBy));
        }
      }
      filters.add(sortedFilter(SortBy.DATE, OrderBy.ASC));
      List<List<Identity>> excludedCases = List.of(List.of(), List.of(bob), List.of(bob, carl));
      List<List<String>> requestedCases = List.of(List.of(),
                                                  List.of("page-abe"),
                                                  List.of("page-zoe", "page-bob", "page-disabled", "page-gone", "page-invited1"));
      int[][] pages = { { 0, 20 }, { 1, 3 }, { 50, 20 } };
      for (Space currentSpace : List.of(space, single)) {
        for (SpaceMemberFilterListAccess.Type type : SpaceMemberFilterListAccess.Type.values()) {
          for (ProfileFilter base : filters) {
            for (List<Identity> excluded : excludedCases) {
              for (List<String> requested : requestedCases) {
                ProfileFilter filter = base.clone();
                filter.setExcludedIdentityList(new ArrayList<>(excluded));
                filter.setRemoteIds(requested.isEmpty() ? null : requested);
                for (int[] page : pages) {
                  String message = currentSpace.getPrettyName() + " " + type + " " + filter.getSorting().sortBy + " "
                      + filter.getSorting().orderBy + " without " + excluded.stream().map(Identity::getRemoteId).toList()
                      + " among " + requested + " at " + page[0] + "," + page[1];
                  assertEquals(message,
                               formerSpaceMembersPage(currentSpace, filter, type, page[0], page[1]),
                               spaceMembersPage(currentSpace, filter, type, page[0], page[1]));
                }
              }
            }
          }
        }
      }
    } finally {
      restartTransaction();
      identityStorage.processEnabledIdentity(disabled, true);
      identityStorage.processEnabledIdentity(disabledToo, true);
      identityStorage.processEnabledIdentity(gone, true);
      identityStorage.processEnabledIdentity(disabledNoLast, true);
      identityStorage.deleteIdentity(spaceNamedAsMember);
    }
  }

  public void testSpaceMembersPageStatementsDoNotGrowWithTheMembers() throws Exception {
    String[] usernames = new String[50];
    for (int i = 0; i < usernames.length; i++) {
      usernames[i] = "statements" + (i + 10);
      createPageMember(usernames[i], "First" + i, "Last" + i);
    }
    Space small = createPageSpace("smallspace", Arrays.copyOf(usernames, 5), new String[] {});
    Space large = createPageSpace("largespace", usernames, new String[] {});

    // One statement to tell the space has members, one for the page, one for
    // its identities and properties, one for their experiences
    assertEquals(4, countFirstPageStatements(small, 5));
    assertEquals(4, countFirstPageStatements(large, 5));
    assertEquals(4, countFirstPageStatements(large, 20));
  }

  public void testSpaceMembersPageOfNobodySendsOneStatement() throws Exception {
    createPageMember("nobody-member", "Ann", "Smith");
    createPageMember("nobody-invited", "Bob", "Adams");
    createPageMember("nobody-other", "Carl", "Zimmer");
    Identity disabled = createPageMember("nobody-disabled", "Dan", "Baker");
    Space space = createPageSpace("nobodyspace", new String[] { "nobody-member" }, new String[] {});
    Space other = createPageSpace("nobodyotherspace",
                                  new String[] { "nobody-member", "nobody-disabled" },
                                  new String[] {});
    other.setInvitedUsers(new String[] { "nobody-invited" });
    spaceStorage.saveSpace(other, false);
    identityStorage.processEnabledIdentity(disabled, false);

    try {
      ProfileFilter excluding = new ProfileFilter();
      excluding.setExcludedIdentityList(List.of(new Identity(OrganizationIdentityProvider.NAME, "nobody-invited")));
      ProfileFilter requesting = new ProfileFilter();
      requesting.setRemoteIds(List.of("nobody-other"));

      assertEquals(1, countEmptyPageStatements(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.INVITED));
      assertEquals(1, countEmptyPageStatements(other, excluding, SpaceMemberFilterListAccess.Type.INVITED));
      assertEquals(1, countEmptyPageStatements(other, requesting, SpaceMemberFilterListAccess.Type.INVITED));
      assertEquals(1, countEmptyPageStatements(space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.DISABLED));
      // A list of one disabled user: one statement for the user, two to read it
      getService(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);
      assertEquals(3,
                   countPageStatements(identityStorage,
                                       other,
                                       new ProfileFilter(),
                                       SpaceMemberFilterListAccess.Type.DISABLED,
                                       20,
                                       1));
    } finally {
      restartTransaction();
      identityStorage.processEnabledIdentity(disabled, true);
    }
  }

  public void testSpaceMembersPageLeavesOutAnIdentityNoLongerFound() throws Exception {
    Identity member = createPageMember("removed-member", "Ann", "Smith");
    Space space = createPageSpace("removedspace", new String[] { "removed-member" }, new String[] {});
    // The second identifier stands for an identity removed after the page was
    // looked for
    IdentityStorage searchStorage = searchStorage(List.of(member.getId(), "999999999"));
    ProfileFilter filter = new ProfileFilter();
    filter.setName("removed");
    getService(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);

    List<Identity> page = searchStorage.getSpaceMemberIdentitiesByProfileFilter(space,
                                                                                filter,
                                                                                SpaceMemberFilterListAccess.Type.MEMBER,
                                                                                0,
                                                                                20);

    assertEquals(List.of("removed-member"), page.stream().map(Identity::getRemoteId).toList());
  }

  public void testSpaceMembersPageDoesNotReadTheCachedIdentitiesAgain() throws Exception {
    String[] usernames = new String[12];
    for (int i = 0; i < usernames.length; i++) {
      usernames[i] = "cached" + (i + 10);
      createPageMember(usernames[i], "First" + i, "Last" + i);
    }
    Space space = createPageSpace("cachedspace", usernames, new String[] {});
    countFirstPageStatements(space, 10);

    // Another page of the same users: only the page is looked for
    assertEquals(2,
                 countPageStatements(identityStorage, space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.MEMBER, 9, 9));

    // The identities are cached, not their profiles: read together again
    getService(SocialStorageCacheService.class).getProfileCache().clearCache();
    assertEquals(4,
                 countPageStatements(identityStorage, space, new ProfileFilter(), SpaceMemberFilterListAccess.Type.MEMBER, 8, 8));
  }

  public void testSpaceMembersSearchPageReadsTheIdentitiesTogether() throws Exception {
    String[] usernames = new String[12];
    List<String> identityIds = new ArrayList<>();
    for (int i = 0; i < usernames.length; i++) {
      usernames[i] = "search" + (i + 10);
      identityIds.add(createPageMember(usernames[i], "First" + i, "Last" + i).getId());
    }
    Space space = createPageSpace("searchspace", usernames, new String[] {});
    ProfileSearchConnector connector = mock(ProfileSearchConnector.class);
    IdentityStorage searchStorage = searchStorage(connector, identityIds);
    ProfileFilter filter = new ProfileFilter();
    filter.setName("search");
    filter.setExcludedIdentityList(List.of(new Identity(OrganizationIdentityProvider.NAME, usernames[0])));
    getService(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);

    // One statement for the member usernames, one for the identities and
    // properties, one for their experiences
    assertEquals(3,
                 countPageStatements(searchStorage, space, filter, SpaceMemberFilterListAccess.Type.MEMBER, 12, 12));

    ArgumentCaptor<ProfileFilter> searched = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(connector).search(any(), searched.capture(), any(), anyLong(), anyLong());
    assertEquals(Arrays.stream(usernames).skip(1).toList(), searched.getValue().getRemoteIds().stream().sorted().toList());
  }

  private IdentityStorage searchStorage(List<String> identityIds) throws IllegalAccessException {
    return searchStorage(mock(ProfileSearchConnector.class), identityIds);
  }

  private IdentityStorage searchStorage(ProfileSearchConnector connector,
                                        List<String> identityIds) throws IllegalAccessException {
    when(connector.search(any(), any(), any(), anyLong(), anyLong())).thenReturn(identityIds);
    IdentityStorage searchStorage = new RDBMSIdentityStorageImpl(getService(IdentityDAO.class),
                                                                 getService(SpaceMemberDAO.class),
                                                                 getService(FileService.class),
                                                                 getService(OrganizationService.class));
    FieldUtils.writeField(searchStorage, "profileSearchConnector", connector, true);
    return searchStorage;
  }

  private int countFirstPageStatements(Space space, int limit) throws Exception {
    getService(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);
    return countPageStatements(identityStorage,
                               space,
                               new ProfileFilter(),
                               SpaceMemberFilterListAccess.Type.MEMBER,
                               limit,
                               limit);
  }

  private int countEmptyPageStatements(Space space,
                                       ProfileFilter filter,
                                       SpaceMemberFilterListAccess.Type type) throws Exception {
    getService(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);
    return countPageStatements(identityStorage, space, filter, type, 20, 0);
  }

  private int countPageStatements(IdentityStorage storage,
                                  Space space,
                                  ProfileFilter filter,
                                  SpaceMemberFilterListAccess.Type type,
                                  int limit,
                                  int expectedSize) throws Exception {
    restartTransaction();
    Statistics statistics = getService(EntityManagerService.class).getEntityManager()
                                                                  .getEntityManagerFactory()
                                                                  .unwrap(SessionFactory.class)
                                                                  .getStatistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    List<Identity> page = storage.getSpaceMemberIdentitiesByProfileFilter(space, filter, type, 0, limit);
    assertEquals(expectedSize, page.size());
    page.forEach(identity -> assertNotNull(identity.getProfile().getFullName()));
    return (int) statistics.getPrepareStatementCount();
  }

  private List<String> spaceMembersPage(Space space,
                                        ProfileFilter filter,
                                        SpaceMemberFilterListAccess.Type type,
                                        int offset,
                                        int limit) {
    return identityStorage.getSpaceMemberIdentitiesByProfileFilter(space, filter, type, offset, limit)
                          .stream()
                          .map(Identity::getRemoteId)
                          .toList();
  }

  private List<String> formerSpaceMembersPage(Space space,
                                              ProfileFilter filter,
                                              SpaceMemberFilterListAccess.Type type,
                                              int offset,
                                              int limit) {
    SpaceMemberDAO spaceMemberDAO = getService(SpaceMemberDAO.class);
    long spaceId = Long.parseLong(space.getId());
    List<String> usernames = SpaceMemberFilterListAccess.Type.DISABLED.equals(type) ?
        spaceMemberDAO.getDisabledSpaceMembers(spaceId, 0, Integer.MAX_VALUE) :
        spaceMemberDAO.getSpaceMembers(spaceId, SpaceMembershipStatus.valueOf(type.name()), 0, Integer.MAX_VALUE);
    List<String> excluded = filter.getExcludedIdentityList().stream().map(Identity::getRemoteId).toList();
    List<String> requested = filter.getRemoteIds();
    usernames = usernames.stream()
                         .filter(username -> !excluded.contains(username)
                                             && (requested == null || requested.isEmpty() || requested.contains(username)))
                         .distinct()
                         .toList();
    if (usernames.size() > 1) {
      String field = filter.getSorting().sortBy.getFieldName();
      List<String> sorted = new ArrayList<>(spaceMemberDAO.sortSpaceMembers(usernames,
                                                                            field,
                                                                            filter.getSorting().orderBy.name(),
                                                                            false)
                                                          .stream()
                                                          .distinct()
                                                          .toList());
      for (int start = 0, end = 0; start < sorted.size(); start = end) {
        String value = sortValue(sorted.get(start), field);
        for (end = start + 1; end < sorted.size() && value.equals(sortValue(sorted.get(end), field)); end++) {
          // Same sort value
        }
        sorted.subList(start, end)
              .sort(Comparator.comparingLong(username -> Long.parseLong(identityStorage.findIdentityId(OrganizationIdentityProvider.NAME,
                                                                                                      username))));
      }
      usernames = sorted;
    }
    return usernames.stream().skip(offset).limit(limit).toList();
  }

  private String sortValue(String username, String field) {
    Profile profile = identityStorage.findIdentity(OrganizationIdentityProvider.NAME, username).getProfile();
    return String.valueOf(profile.getProperty(field)).toLowerCase();
  }

  private ProfileFilter sortedFilter(SortBy sortBy, OrderBy orderBy) {
    ProfileFilter filter = new ProfileFilter();
    filter.setSorting(new Sorting(sortBy, orderBy));
    return filter;
  }

  private Identity createPageMember(String username, String firstName, String lastName) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, username);
    identityStorage.saveIdentity(identity);
    saveNames(identity, firstName, lastName);
    tearDownIdentityList.add(identity);
    return identity;
  }

  private void saveNames(Identity identity, String firstName, String lastName) {
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, firstName);
    if (lastName != null) {
      profile.setProperty(Profile.LAST_NAME, lastName);
    }
    profile.setProperty(Profile.FULL_NAME, lastName == null ? firstName : firstName + " " + lastName);
    identityStorage.saveProfile(profile);
  }

  private Space createPageSpace(String name, String[] members, String[] managers) throws Exception {
    Space space = new Space();
    space.setDisplayName(name);
    space.setPrettyName(name);
    space.setRegistration(Space.OPEN);
    space.setDescription(name);
    space.setVisibility(Space.PUBLIC);
    space.setGroupId(SpaceUtils.createGroup(name, "root"));
    space.setUrl(name);
    space.setManagers(managers);
    space.setMembers(members);
    space.setInvitedUsers(new String[] {});
    space.setPendingUsers(new String[] {});
    spaceStorage.saveSpace(space, true);
    tearDownSpaceList.add(space);
    return space;
  }

  private Identity createUserIdentity(String username, boolean external) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, username);
    identityStorage.saveIdentity(identity);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.EXTERNAL, String.valueOf(external));
    identityStorage.saveProfile(profile);
    identity.setProfile(profile);
    tearDownIdentityList.add(identity);
    return identity;
  }

  private void assertReadBack(Profile profile) {
    assertEquals("[Team A]", profile.getProperty("bracketedText"));
    assertEquals("[\"a\",\"b\"]", profile.getProperty("arrayOfTexts"));
    assertEquals("[{\"value\":\"a\"}] x]", profile.getProperty("arrayFollowedByText"));
    assertEquals("[{\"value\":\"a\"}]\u0000 x]", profile.getProperty("arrayFollowedByNul"));
    assertEquals("[{a:b}]", profile.getProperty("arrayWithUnquotedName"));
    assertEquals("[{'a':'b'}]", profile.getProperty("arrayWithSingleQuotes"));
    assertEquals("[{\"a\":\"b\"},]", profile.getProperty("arrayWithTrailingComma"));
    assertEquals("[{\"a\":\"b\";\"c\":\"d\"}]", profile.getProperty("objectWithSemicolon"));
    assertEquals("[{\"value\":\"x\"},{\"value\":\"y\",\"value\":\"z\"}]", profile.getProperty("objectWithRepeatedName"));
    assertEquals(new ArrayList<>(), profile.getProperty("emptyArray"));
    assertEquals(new ArrayList<>(List.of(Map.of("value", "a"))), profile.getProperty("arrayOfValueObjects"));
    assertEquals(new ArrayList<>(List.of(Map.of("key", "k", "value", "v"))), profile.getProperty("arrayOfKeyValueObjects"));
    assertTrue(profile.getProperty("emptyArray") instanceof ArrayList<?>);
    assertTrue(profile.getProperty("arrayOfValueObjects") instanceof ArrayList<?>);
  }

}
