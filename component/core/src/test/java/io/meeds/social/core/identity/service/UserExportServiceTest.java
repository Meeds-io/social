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
package io.meeds.social.core.identity.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.MembershipHandler;
import org.exoplatform.services.organization.NestedMembership;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.services.organization.search.UserSearchService;
import org.exoplatform.social.core.identity.ProfileFilterListAccess;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.IdentityWithRelationship;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.storage.api.IdentityStorage;

import io.meeds.social.core.identity.model.UserExportFilter;
import io.meeds.social.core.identity.model.UserExportResult;
import io.meeds.social.organizationalunit.plugin.GroupAclPlugin;

import lombok.SneakyThrows;

@RunWith(MockitoJUnitRunner.class)
public class UserExportServiceTest {

  private static final String                        EXPORT_ID          = "123";

  private static final String                        QUERY_TERM         = "abc";

  private static final String                        USER_NAME_FIELD    = "userName";

  private static final String                        EXPORTED_USER_LINE =
                                                                        "john,John,Doe,john@example.com,TRUE,Internal,/platform/users";

  private static final String                        USERS_GROUP        = "/platform/users";

  private static final String                        ORGANIZATION_GROUP = "/organization";

  private static final String                        NESTED_GROUP       = "/sales";

  private static final String                        EXPORTED_GROUP_MEMBER_LINE =
                                                                                "john,John,Doe,john@example.com,TRUE,Internal,/organization;/sales";

  private static final String                        EXPORTED_DIRECT_GROUP_MEMBER_LINE =
                                                                                "john,John,Doe,john@example.com,TRUE,Internal,/organization";

  private static final String                        EMAIL              = "john@example.com";

  private static final String                        LAST_NAME          = "Doe";

  private static final String                        FIRST_NAME         = "John";

  private static final String                        TEST_USER1         = "root";

  private static final String                        TEST_USER2         = "john";

  private static final String                        EXTERNAL_USER_TYPE = "EXTERNAL";

  private static final String                        MANAGER            = "mary";

  private static final String                        OUTSIDER           = "outsider";

  private static final String                        ADMINISTRATORS_GROUP = "/platform/administrators";

  private static final String                        SPACE_GROUP        = "/spaces/team";

  private static final String                        MEMBER_IDENTITY_ID = "5";

  private static final long                          EMAIL_PROPERTY_ID  = 7L;

  private static final long                          OTHER_PROPERTY_ID  = 8L;

  @Mock
  private IdentityManager                            identityManager;

  @Mock
  private UserSearchService                          userSearchService;

  @Mock
  private OrganizationService                        organizationService;

  @Mock
  private UserACL                                    userAcl;

  @Mock
  private ProfilePropertyService                     profilePropertyService;

  @Mock
  private MembershipHandler                          membershipHandler;

  @Mock
  private ListAccess<User>                           listAccess;

  @Mock
  private ListAccess<Identity>                       identityListAccess;

  @InjectMocks
  private UserExportService                          service;

  @Before
  public void setUp() {
    when(organizationService.getMembershipHandler()).thenReturn(membershipHandler);
    service.init();
  }

  @After
  public void teardown() {
    service.stop();
  }

  @Test
  @SneakyThrows
  public void testExportUsers() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    UserExportResult exportResult = service.exportUsers(filter, TEST_USER1);
    assertNotNull(exportResult);
    assertNotNull(exportResult.getExportId());
    assertNotNull(exportResult.retrieveExportPath());
  }

  @Test
  @SneakyThrows
  public void testExportUsersWritesCsv() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setSortField("title");
    filter.setSortDirection("desc");
    filter.setExcludeCurrentUser(true);
    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);

    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(profile.getEmail()).thenReturn(EMAIL);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);

    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      any(ProfileFilter.class),
                                                      eq(true))).thenReturn(identityListAccess);
    when(identityListAccess.load(0, 10)).thenReturn(new Identity[] { identity });

    Membership membership = mock(Membership.class);
    when(membership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(membership));

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, TEST_USER1, exportResult);
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      String header = reader.readLine();
      String line = reader.readLine();
      assertTrue(header.contains(USER_NAME_FIELD));
      assertEquals(EXPORTED_USER_LINE, line);
    }
  }

  /**
   * The e-mail search of an export matches every address, the hidden ones
   * included, for an administrator only
   */
  @Test
  @SneakyThrows
  public void testExportMatchesEveryEmailAddressForAdministratorsOnly() {
    ArgumentCaptor<ProfileFilter> filterCaptor = ArgumentCaptor.forClass(ProfileFilter.class);
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      filterCaptor.capture(),
                                                      eq(true))).thenReturn(identityListAccess);
    when(identityListAccess.load(0, 10)).thenReturn(new Identity[0]);
    UserExportFilter filter = new UserExportFilter();
    filter.setQuery("john@example.com");
    filter.setSearchEmail(true);

    service.exportUsers(filter, MANAGER, prepareExportResult());
    assertTrue(filterCaptor.getValue().isSearchEmail());
    assertFalse(filterCaptor.getValue().isSearchHiddenEmail());

    viewerIsAdministrator(TEST_USER1);
    service.exportUsers(filter, TEST_USER1, prepareExportResult());
    assertTrue(filterCaptor.getValue().isSearchEmail());
    assertTrue(filterCaptor.getValue().isSearchHiddenEmail());
  }

  /**
   * An export selects users through groups, spaces or names: outside
   * administrators, whatever it selects stays inside the groups the requester
   * manages, and a request that goes beyond them is refused, no export
   * starting
   */
  @Test
  public void testExportWithNoGroupIsRefused() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    assertExportRefused(new UserExportFilter());
  }

  @Test
  public void testExportByNameWithNoGroupIsRefused() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setQuery(QUERY_TERM);
    filter.setSearchEmail(true);
    assertExportRefused(filter);
  }

  @Test
  public void testExportOfAnUnmanagedGroupIsRefused() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ADMINISTRATORS_GROUP));
    assertExportRefused(filter);
  }

  @Test
  public void testExportOfManagedAndUnmanagedGroupsIsRefused() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP, ADMINISTRATORS_GROUP));
    assertExportRefused(filter);
  }

  /**
   * Disabled users are searched by name apart from the groups
   */
  @Test
  public void testExportOfDisabledUsersByNameIsRefused() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setDisabled(true);
    filter.setQuery(QUERY_TERM);
    assertExportRefused(filter);
  }

  @Test
  @SneakyThrows
  public void testExportOfTheManagedGroupsIsAllowed() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setQuery(QUERY_TERM);

    UserExportResult exportResult = service.exportUsers(filter, MANAGER);

    assertNotNull(exportResult);
    assertEquals(1, service.exportUsersProcessing.size());
    verify(userAcl).hasPermission(GroupAclPlugin.OBJECT_TYPE,
                                  ORGANIZATION_GROUP,
                                  GroupAclPlugin.LIST_MEMBERS_PERMISSION_TYPE,
                                  MANAGER);
  }

  /**
   * Users are included by name apart from the groups: each one must belong to
   * the groups requested, directly or through nested groups when the export
   * includes them
   */
  @Test
  @SneakyThrows
  public void testExportOfIncludedUsersIsRefusedOutOfTheManagedGroups() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    Membership groupMembership = mock(Membership.class);
    when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    Membership otherGroupMembership = mock(Membership.class);
    when(otherGroupMembership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(groupMembership));
    when(membershipHandler.findMembershipsByUser(OUTSIDER, false)).thenReturn(List.of(otherGroupMembership));

    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setIncludeUsers(List.of(TEST_USER2, OUTSIDER));
    assertExportRefused(filter);

    filter.setIncludeUsers(List.of(TEST_USER2));
    assertNotNull(service.exportUsers(filter, MANAGER));
    assertEquals(1, service.exportUsersProcessing.size());
  }

  @Test
  @SneakyThrows
  public void testExportOfIncludedUsersOfNestedGroupsIsAllowedWhenInheritedMembershipsAreIncluded() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    GroupHandler groupHandler = mock(GroupHandler.class);
    when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    NestedMembership nestedMembership = mock(NestedMembership.class);
    when(nestedMembership.getNestedGroupId()).thenReturn(NESTED_GROUP);
    when(groupHandler.getNestedMemberships(ORGANIZATION_GROUP)).thenReturn(Set.of(nestedMembership));
    when(groupHandler.getNestedMemberships(NESTED_GROUP)).thenReturn(Collections.emptySet());
    Membership nestedGroupMembership = mock(Membership.class);
    when(nestedGroupMembership.getGroupId()).thenReturn(NESTED_GROUP);
    Membership otherGroupMembership = mock(Membership.class);
    when(otherGroupMembership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, true)).thenReturn(List.of(nestedGroupMembership));
    when(membershipHandler.findMembershipsByUser(OUTSIDER, true)).thenReturn(List.of(otherGroupMembership));

    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setIncludeInheritedMemberships(true);
    filter.setIncludeUsers(List.of(OUTSIDER));
    assertExportRefused(filter);

    filter.setIncludeUsers(List.of(TEST_USER2));
    assertNotNull(service.exportUsers(filter, MANAGER));
  }

  /**
   * The members of a space are exported through its group, which the requester
   * must manage as any other group
   */
  @Test
  @SneakyThrows
  public void testExportOfSpaceMembersIsRefusedOutOfTheManagedGroups() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setSpaceIds(List.of(5L));
    try (MockedStatic<SpaceUtils> spaceUtils = mockStatic(SpaceUtils.class)) {
      spaceUtils.when(() -> SpaceUtils.getSpaceGroupIds(eq(MANAGER), anyList())).thenReturn(List.of(SPACE_GROUP));
      assertExportRefused(filter);
      spaceUtils.verify(() -> SpaceUtils.getSpaceGroupIds(MANAGER, List.of("5")));

      viewerManages(MANAGER, ORGANIZATION_GROUP, SPACE_GROUP);
      assertNotNull(service.exportUsers(filter, MANAGER));
    }
  }

  @Test
  @SneakyThrows
  public void testAdministratorExportsAnyUsers() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setIncludeUsers(List.of(OUTSIDER));
    filter.setSpaceIds(List.of(5L));
    filter.setGroupIds(List.of(ADMINISTRATORS_GROUP));

    assertNotNull(service.exportUsers(filter, TEST_USER1));
    verify(userAcl, never()).hasPermission(anyString(), anyString(), anyString(), anyString());
  }

  @Test
  @SneakyThrows
  public void testDownloadUsersExportSuccess() {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    File tempFile = File.createTempFile("users", ".csv");
    try (FileWriter fw = new FileWriter(tempFile)) {
      fw.write("data");
    }
    result.setExportPath(tempFile.getAbsolutePath());
    result.setFinished(true);

    service.exportUsersProcessing.put(EXPORT_ID, result);

    try (InputStream in = service.downloadUsersExport(EXPORT_ID, TEST_USER1)) {
      String content = new BufferedReader(new InputStreamReader(in)).readLine();
      assertEquals("data", content);
    }
  }

  @Test(expected = IllegalAccessException.class)
  public void testDownloadUsersExportWrongUser() throws IllegalAccessException, ObjectNotFoundException {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    result.setFinished(true);
    result.setExportPath("/path/to/file");
    service.exportUsersProcessing.put(EXPORT_ID, result);
    service.downloadUsersExport(EXPORT_ID, TEST_USER2);
  }

  @Test(expected = IllegalStateException.class)
  public void testDownloadUsersExportNotFinished() throws IllegalAccessException, ObjectNotFoundException {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    result.setFinished(false);
    service.exportUsersProcessing.put(EXPORT_ID, result);
    service.downloadUsersExport(EXPORT_ID, TEST_USER1);
  }

  @Test(expected = ObjectNotFoundException.class)
  public void testDownloadUsersExportFileNotFound() throws IllegalAccessException, ObjectNotFoundException {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    result.setFinished(true);
    result.setExportPath("missing.csv");
    service.exportUsersProcessing.put(EXPORT_ID, result);
    service.downloadUsersExport(EXPORT_ID, TEST_USER1);
  }

  @Test
  public void testGetUsersExportResultSuccess() throws IllegalAccessException {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    service.exportUsersProcessing.put(EXPORT_ID, result);
    assertEquals(result, service.getUsersExportResult(EXPORT_ID, TEST_USER1));
  }

  @Test(expected = IllegalAccessException.class)
  public void testGetUsersExportResultWrongUser() throws IllegalAccessException {
    UserExportResult result = new UserExportResult();
    result.setUsername(TEST_USER1);
    service.exportUsersProcessing.put(EXPORT_ID, result);
    service.getUsersExportResult(EXPORT_ID, TEST_USER2);
  }

  @Test
  @SneakyThrows
  public void testGetUsersDisabledQuerySearch() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setDisabled(true);
    filter.setQuery(QUERY_TERM);

    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(profile.getEmail()).thenReturn(EMAIL);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);

    Identity viewerIdentity = mock(Identity.class);
    when(identityManager.getOrCreateUserIdentity(TEST_USER1)).thenReturn(viewerIdentity);

    when(userSearchService.searchUsers(QUERY_TERM, UserStatus.DISABLED)).thenReturn(listAccess);
    when(listAccess.getSize()).thenReturn(1);
    User user = mock(User.class);
    when(user.getUserName()).thenReturn(TEST_USER2);
    when(listAccess.load(anyInt(), anyInt())).thenReturn(new User[] { user });
    when(identityManager.getOrCreateUserIdentity(TEST_USER2)).thenReturn(mock(Identity.class));

    Membership membership = mock(Membership.class);
    when(membership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(membership));

    when(listAccess.getSize()).thenReturn(10);
    when(listAccess.load(anyInt(), anyInt())).thenReturn(new User[] { user });
    when(user.getUserName()).thenReturn(TEST_USER2);
    when(identityManager.getOrCreateUserIdentity(TEST_USER2)).thenReturn(identity);

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, TEST_USER1, exportResult);
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      String header = reader.readLine();
      String line = reader.readLine();
      assertTrue(header.contains(USER_NAME_FIELD));
      assertEquals(EXPORTED_USER_LINE, line);
    }
  }

  @Test
  @SneakyThrows
  public void testExportIncludedUsers() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setIncludeUsers(Collections.singletonList(TEST_USER2));
    filter.setUserType(EXTERNAL_USER_TYPE);

    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(profile.getEmail()).thenReturn(EMAIL);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);
    when(identityManager.getOrCreateUserIdentity(TEST_USER2)).thenReturn(identity);

    Membership membership = mock(Membership.class);
    when(membership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(membership));

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, TEST_USER1, exportResult);
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      String header = reader.readLine();
      String line = reader.readLine();
      assertTrue(header.contains(USER_NAME_FIELD));
      assertEquals(EXPORTED_USER_LINE, line);
    }
  }

  @Test
  @SneakyThrows
  public void testExportGroupMembersRestrictsGroupsColumn() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setIncludeInheritedMemberships(true);

    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(profile.getEmail()).thenReturn(EMAIL);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);

    ArgumentCaptor<ProfileFilter> filterCaptor = ArgumentCaptor.forClass(ProfileFilter.class);
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      filterCaptor.capture(),
                                                      eq(true))).thenReturn(identityListAccess);
    when(identityListAccess.load(0, 10)).thenReturn(new Identity[] { identity });

    GroupHandler groupHandler = mock(GroupHandler.class);
    when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    NestedMembership nestedMembership = mock(NestedMembership.class);
    when(nestedMembership.getNestedGroupId()).thenReturn(NESTED_GROUP);
    when(groupHandler.getNestedMemberships(ORGANIZATION_GROUP)).thenReturn(Set.of(nestedMembership));
    when(groupHandler.getNestedMemberships(NESTED_GROUP)).thenReturn(Collections.emptySet());

    Membership groupMembership = mock(Membership.class);
    when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    Membership nestedGroupMembership = mock(Membership.class);
    when(nestedGroupMembership.getGroupId()).thenReturn(NESTED_GROUP);
    Membership otherGroupMembership = mock(Membership.class);
    when(otherGroupMembership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, true)).thenReturn(List.of(groupMembership,
                                                                                       nestedGroupMembership,
                                                                                       otherGroupMembership));

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, TEST_USER1, exportResult);
    assertEquals(List.of(ORGANIZATION_GROUP), filterCaptor.getValue().getGroupIds());
    assertTrue(filterCaptor.getValue().isIncludeInheritedMemberships());
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      String header = reader.readLine();
      String line = reader.readLine();
      assertTrue(header.contains(USER_NAME_FIELD));
      assertEquals(EXPORTED_GROUP_MEMBER_LINE, line);
    }
  }

  @Test
  @SneakyThrows
  public void testExportGroupDirectMembersRestrictsGroupsColumnToExportedGroup() {
    viewerIsAdministrator(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));

    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(profile.getEmail()).thenReturn(EMAIL);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);

    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      any(ProfileFilter.class),
                                                      eq(true))).thenReturn(identityListAccess);
    when(identityListAccess.load(0, 10)).thenReturn(new Identity[] { identity });

    Membership groupMembership = mock(Membership.class);
    when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    Membership nestedGroupMembership = mock(Membership.class);
    when(nestedGroupMembership.getGroupId()).thenReturn(NESTED_GROUP);
    Membership otherGroupMembership = mock(Membership.class);
    when(otherGroupMembership.getGroupId()).thenReturn(USERS_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(groupMembership,
                                                                                 nestedGroupMembership,
                                                                                 otherGroupMembership));

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, TEST_USER1, exportResult);
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      String header = reader.readLine();
      String line = reader.readLine();
      assertTrue(header.contains(USER_NAME_FIELD));
      assertEquals(EXPORTED_DIRECT_GROUP_MEMBER_LINE, line);
    }
  }

  /**
   * The e-mail column of an export is what the people directory shows to the
   * exporter: an administrator, and the owner of an address, get it whatever
   * its settings, while any other exporter gets it only when the platform
   * displays e-mail addresses and its owner did not hide theirs
   */
  @Test
  public void testManagerExportGivesTheEmailItsOwnerDidNotHide() {
    assertEquals(exportedMemberLine(EMAIL),
                 exportMemberRow(MANAGER, false, emailSetting(true, true), List.of(OTHER_PROPERTY_ID)));
  }

  @Test
  public void testManagerExportLeavesEmptyTheEmailItsOwnerHid() {
    assertEquals(exportedMemberLine(""),
                 exportMemberRow(MANAGER, false, emailSetting(true, true), List.of(OTHER_PROPERTY_ID, EMAIL_PROPERTY_ID)));
  }

  @Test
  public void testManagerExportLeavesEmptyTheEmailWhileThePropertyIsInactive() {
    assertEquals(exportedMemberLine(""),
                 exportMemberRow(MANAGER, false, emailSetting(false, true), Collections.emptyList()));
  }

  @Test
  public void testManagerExportLeavesEmptyTheEmailWhileThePropertyIsNotVisible() {
    assertEquals(exportedMemberLine(""),
                 exportMemberRow(MANAGER, false, emailSetting(true, false), Collections.emptyList()));
  }

  @Test
  public void testManagerExportLeavesEmptyTheEmailWhenThePlatformHasNoEmailProperty() {
    assertEquals(exportedMemberLine(""),
                 exportMemberRow(MANAGER, false, null, Collections.emptyList()));
  }

  @Test
  public void testAdministratorExportGivesEveryEmail() {
    assertEquals(exportedMemberLine(EMAIL),
                 exportMemberRow(TEST_USER1, true, emailSetting(false, false), List.of(EMAIL_PROPERTY_ID)));
  }

  @Test
  public void testExporterOwnRowGivesItsEmail() {
    assertEquals(exportedMemberLine(EMAIL),
                 exportMemberRow(TEST_USER2, false, emailSetting(true, true), List.of(EMAIL_PROPERTY_ID)));
  }

  private String exportedMemberLine(String email) {
    return String.format("%s,%s,%s,%s,TRUE,Internal,%s", TEST_USER2, FIRST_NAME, LAST_NAME, email, ORGANIZATION_GROUP);
  }

  /**
   * A groups manager who leaves themselves out of the export of a group they
   * manage gets the other members of that group, while the export that keeps
   * them is unchanged
   */
  @Test
  @SneakyThrows
  public void testManagerLeftOutOfAGroupExportGetsItsOtherMembers() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    IdentityStorage databaseStorage = mockDatabaseSearch(MANAGER);
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));

    filter.setExcludeCurrentUser(true);
    assertEquals(List.of(TEST_USER2), exportUserNames(filter, MANAGER));
    filter.setExcludeCurrentUser(false);
    assertEquals(List.of(TEST_USER2, MANAGER), exportUserNames(filter, MANAGER));
    verify(databaseStorage, never()).getIdentitiesWithRelationships(anyString(), any(), any(), anyInt(), anyInt());
  }

  /**
   * An administrator who leaves themselves out of the export of the internal
   * users gets the other internal users
   */
  @Test
  @SneakyThrows
  public void testAdministratorLeftOutOfTheInternalUsersExportGetsTheOthers() {
    viewerIsAdministrator(TEST_USER1);
    IdentityStorage databaseStorage = mockDatabaseSearch(TEST_USER1);
    UserExportFilter filter = new UserExportFilter();
    filter.setUserType("internal");

    filter.setExcludeCurrentUser(true);
    assertEquals(List.of(TEST_USER2, MANAGER), exportUserNames(filter, TEST_USER1));
    filter.setExcludeCurrentUser(false);
    assertEquals(List.of(TEST_USER1, TEST_USER2, MANAGER), exportUserNames(filter, TEST_USER1));
    verify(databaseStorage, never()).getIdentitiesWithRelationships(anyString(), any(), any(), anyInt(), anyInt());
  }

  /**
   * A groups manager who leaves themselves out of the export of a group whose
   * members fill more than a page, the manager being in the first one, gets
   * every other member
   */
  @Test
  @SneakyThrows
  public void testManagerLeftOutOfAGroupExportOverSeveralPagesGetsEveryOtherMember() {
    viewerManages(MANAGER, ORGANIZATION_GROUP);
    List<Identity> members = new ArrayList<>();
    members.add(userIdentity("100", MANAGER, false));
    for (int i = 1; i <= 11; i++) {
      members.add(userIdentity(String.valueOf(100 + i), "member" + i, false));
    }
    when(identityManager.getOrCreateUserIdentity(MANAGER)).thenReturn(members.get(0));
    IdentityStorage databaseStorage = mock(IdentityStorage.class);
    when(databaseStorage.getIdentities(anyString(),
                                       any(),
                                       any(),
                                       anyBoolean(),
                                       any(),
                                       any(),
                                       any(),
                                       any(),
                                       eq(List.of(ORGANIZATION_GROUP)),
                                       any(),
                                       anyBoolean(),
                                       anyLong(),
                                       anyLong())).thenAnswer(invocation -> members.stream()
                                                                                   .skip(invocation.<Long> getArgument(11))
                                                                                   .limit(invocation.<Long> getArgument(12))
                                                                                   .toList());
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      any(ProfileFilter.class),
                                                      eq(true))).thenAnswer(invocation -> new ProfileFilterListAccess(databaseStorage,
                                                                                                                      invocation.getArgument(0),
                                                                                                                      invocation.getArgument(1),
                                                                                                                      invocation.getArgument(2)));
    Membership groupMembership = mock(Membership.class);
    when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    when(membershipHandler.findMembershipsByUser(anyString(), eq(false))).thenReturn(List.of(groupMembership));
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));
    filter.setExcludeCurrentUser(true);

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, MANAGER, exportResult);

    List<String> exportedUserNames = readUserNames(exportResult);
    assertEquals(members.stream().skip(1).map(Identity::getRemoteId).toList(), exportedUserNames);
    assertEquals(exportedUserNames.size(), exportResult.getProcessedCount());
    assertTrue(exportResult.isFinished());
  }

  /**
   * Serves the export's search with the platform's own list access over a
   * mocked database storage: root, john and mary are internal users, outsider
   * an external one, and the members of the managed group are mary and john
   *
   * @param exporter the user exporting
   * @return the mocked database storage
   */
  @SneakyThrows
  private IdentityStorage mockDatabaseSearch(String exporter) {
    List<Identity> users = List.of(userIdentity("1", TEST_USER1, false),
                                   userIdentity("2", TEST_USER2, false),
                                   userIdentity("3", MANAGER, false),
                                   userIdentity("4", OUTSIDER, true));
    users.stream()
         .filter(identity -> identity.getRemoteId().equals(exporter))
         .forEach(identity -> when(identityManager.getOrCreateUserIdentity(exporter)).thenReturn(identity));
    IdentityStorage databaseStorage = mock(IdentityStorage.class);
    lenient().when(databaseStorage.getIdentities(anyString(),
                                                 any(),
                                                 any(),
                                                 anyBoolean(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 any(),
                                                 anyBoolean(),
                                                 anyLong(),
                                                 anyLong()))
             .thenAnswer(invocation -> {
               String userType = invocation.getArgument(4);
               List<String> groupIds = invocation.getArgument(8);
               return users.stream()
                           .filter(identity -> groupIds == null
                                               || (groupIds.contains(ORGANIZATION_GROUP)
                                                   && List.of(MANAGER, TEST_USER2).contains(identity.getRemoteId())))
                           .filter(identity -> !"internal".equals(userType) || !identity.isExternal())
                           .skip(invocation.<Long> getArgument(11))
                           .limit(invocation.<Long> getArgument(12))
                           .toList();
             });
    lenient().when(databaseStorage.getIdentitiesWithRelationships(anyString(), any(), any(), anyInt(), anyInt()))
             .thenReturn(users.stream().map(IdentityWithRelationship::new).toList());
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      any(ProfileFilter.class),
                                                      eq(true))).thenAnswer(invocation -> new ProfileFilterListAccess(databaseStorage,
                                                                                                                      invocation.getArgument(0),
                                                                                                                      invocation.getArgument(1),
                                                                                                                      invocation.getArgument(2)));
    Membership groupMembership = mock(Membership.class);
    lenient().when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    lenient().when(membershipHandler.findMembershipsByUser(anyString(), eq(false))).thenReturn(List.of(groupMembership));
    return databaseStorage;
  }

  private Identity userIdentity(String id, String username, boolean external) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, username);
    identity.setId(id);
    identity.setEnable(true);
    if (external) {
      identity.getProfile().setProperty(Profile.EXTERNAL, "true");
    }
    return identity;
  }

  /**
   * Exports the users the filter selects and gives the user name of each row
   */
  @SneakyThrows
  private List<String> exportUserNames(UserExportFilter filter, String exporter) {
    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, exporter, exportResult);
    return readUserNames(exportResult);
  }

  /**
   * Gives the user name of each row of a written export
   */
  @SneakyThrows
  private List<String> readUserNames(UserExportResult exportResult) {
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      reader.readLine();
      return reader.lines().map(line -> line.substring(0, line.indexOf(','))).toList();
    }
  }

  private ProfilePropertySetting emailSetting(boolean active, boolean visible) {
    ProfilePropertySetting emailSetting = new ProfilePropertySetting();
    emailSetting.setId(EMAIL_PROPERTY_ID);
    emailSetting.setPropertyName(Profile.EMAIL);
    emailSetting.setActive(active);
    emailSetting.setVisible(visible);
    return emailSetting;
  }

  /**
   * Exports the one member of a group, john, as the exporter, and returns the
   * row written for him
   */
  @SneakyThrows
  private String exportMemberRow(String exporter,
                                 boolean administrator,
                                 ProfilePropertySetting emailSetting,
                                 List<Long> hiddenPropertyIds) {
    if (administrator) {
      viewerIsAdministrator(exporter);
    }
    UserExportFilter filter = new UserExportFilter();
    filter.setGroupIds(List.of(ORGANIZATION_GROUP));

    Identity identity = mock(Identity.class);
    Profile profile = mock(Profile.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER2);
    when(identity.getProfile()).thenReturn(profile);
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(FIRST_NAME);
    when(profile.getProperty(Profile.LAST_NAME)).thenReturn(LAST_NAME);
    when(identity.isEnable()).thenReturn(true);
    when(identity.isExternal()).thenReturn(false);
    lenient().when(profile.getEmail()).thenReturn(EMAIL);
    lenient().when(identity.getId()).thenReturn(MEMBER_IDENTITY_ID);
    lenient().when(profilePropertyService.getProfileSettingByName(Profile.EMAIL)).thenReturn(emailSetting);
    lenient().when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(MEMBER_IDENTITY_ID)))
             .thenReturn(hiddenPropertyIds);

    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME),
                                                      any(ProfileFilter.class),
                                                      eq(true))).thenReturn(identityListAccess);
    when(identityListAccess.load(0, 10)).thenReturn(new Identity[] { identity });

    Membership groupMembership = mock(Membership.class);
    when(groupMembership.getGroupId()).thenReturn(ORGANIZATION_GROUP);
    when(membershipHandler.findMembershipsByUser(TEST_USER2, false)).thenReturn(List.of(groupMembership));

    UserExportResult exportResult = prepareExportResult();
    service.exportUsers(filter, exporter, exportResult);
    try (InputStream in = new FileInputStream(exportResult.retrieveExportPath())) {
      BufferedReader reader = new BufferedReader(new InputStreamReader(in));
      reader.readLine();
      return reader.readLine();
    }
  }

  private void assertExportRefused(UserExportFilter filter) {
    assertThrows(IllegalAccessException.class, () -> service.exportUsers(filter, MANAGER));
    assertTrue(service.exportUsersProcessing.isEmpty());
  }

  private void viewerIsAdministrator(String username) {
    org.exoplatform.services.security.Identity viewer = mock(org.exoplatform.services.security.Identity.class);
    when(userAcl.getUserIdentity(username)).thenReturn(viewer);
    when(userAcl.isAdministrator(viewer)).thenReturn(true);
  }

  private void viewerManages(String username, String... groupIds) {
    for (String groupId : groupIds) {
      lenient().when(userAcl.hasPermission(GroupAclPlugin.OBJECT_TYPE,
                                           groupId,
                                           GroupAclPlugin.LIST_MEMBERS_PERMISSION_TYPE,
                                           username))
               .thenReturn(true);
    }
  }

  private UserExportResult prepareExportResult() throws IOException {
    String exportId = UUID.randomUUID().toString();
    File file = Files.createTempFile(String.format("users-%s_", exportId), ".csv").toFile();
    file.deleteOnExit();

    UserExportResult exportResult = new UserExportResult();
    exportResult.setExportId(exportId);
    exportResult.setExportPath(file.getAbsolutePath());
    exportResult.setUsername(TEST_USER1);
    return exportResult;
  }

}
