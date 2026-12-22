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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnit;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.MockitoRule;
import org.springframework.beans.factory.annotation.Qualifier;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.MembershipHandler;
import org.exoplatform.services.organization.MembershipTypeHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.Query;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.services.organization.idm.UserImpl;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.impl.LocaleConfigImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.exoplatform.web.login.recovery.PasswordRecoveryService;
import org.exoplatform.web.security.security.CookieTokenService;

import io.meeds.portal.security.service.SessionRevocationService;
import io.meeds.social.core.identity.model.UserImportResult;
import io.meeds.social.core.identity.plugin.AccountKindPlugin;

import lombok.SneakyThrows;

@SuppressWarnings("unchecked")
@RunWith(MockitoJUnitRunner.Silent.class)
public class UserImportServiceTest {

  private static final String     END_SESSIONS  = "sessions";

  private static final String     COMMIT_EVENT  = "commit";

  private static final String     WRITE_EVENT   = "write";

  private static final String     UPLOAD_ID     = "id";

  private static final String     NOT_FOUND_ID  = "x";

  private static final String     KEPT_SESSION  = "browser-session";

  private static final String     ROOT_GIVEN    = "ROOT";

  private static final String     ROOT_STORED   = "Root";

  private static final String     COMPANY_VALUE = "ACME";

  private static final String     COMPANY_PROP  = "company";

  private static final String     TEST_USER_2   = "mod";

  private static final String     TEST_USER_1   = "ghost";

  private static final String     HEADER_LINE_1 = "userName,password,enabled,email,firstName,lastName";

  private static final String     HEADER_LINE_2 = "userName,password,enabled,email,firstName,lastName,onboardUser";

  private static final String     HEADER_LINE_3 = "userName,password,enabled,email,firstName,lastName,aboutMe";

  private static final String     HEADER_LINE_4 = "userName,password,email,firstName,lastName";

  private static final String     HEADER_LINE_5 = "userName,email,firstName,lastName";

  private static final String     URL           = "http://localhost";

  @Rule
  public final MockitoRule        rule          = MockitoJUnit.rule();

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private OrganizationService     organizationService;

  @Mock
  private ProfilePropertyService  profilePropertyService;

  @Mock
  private LocaleConfigService     localeConfigService;

  @Mock
  private PasswordRecoveryService passwordRecoveryService;

  @Mock
  private UploadService           uploadService;

  @Mock
  private UserHandler             userHandler;

  @Mock
  private GroupHandler            groupHandler;

  @Mock
  private MembershipTypeHandler   membershipTypeHandler;

  @Mock
  private MembershipHandler       membershipHandler;

  @Mock
  private Identity                userIdentity;

  @Mock
  private Profile                 profile;

  @Mock
  private UploadResource          uploadResource;

  @Mock
  private ExecutorService         executorService;

  @Mock
  private UserACL                 userAcl;

  @Mock
  private CookieTokenService      cookieTokenService;

  @Mock
  private SessionRevocationService sessionRevocationService;

  @InjectMocks
  private UserImportService       service;

  private AccountKindService      accountKindService;

  private File                    tempDir;

  @Before
  @SneakyThrows
  public void setUp() {
    when(organizationService.getUserHandler()).thenReturn(userHandler);
    when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    when(organizationService.getMembershipTypeHandler()).thenReturn(membershipTypeHandler);
    when(organizationService.getMembershipHandler()).thenReturn(membershipHandler);

    when(userIdentity.getProfile()).thenReturn(profile);
    LocaleConfigImpl localeConfig = new LocaleConfigImpl();
    localeConfig.setLocale(Locale.ENGLISH);
    when(localeConfigService.getDefaultLocaleConfig()).thenReturn(localeConfig);
    when(identityManager.getOrCreateUserIdentity(anyString())).thenReturn(userIdentity);

    accountKindService = new AccountKindService(organizationService, userAcl, List.of());
    service.setAccountKindService(accountKindService);

    tempDir = Files.createTempDirectory("uimport-test").toFile();
    service.init();
    service.importExecutorService = executorService;
    doAnswer(invocation -> {
      invocation.getArgument(0, Runnable.class).run();
      return null;
    }).when(executorService).execute(any());
  }

  @After
  public void tearDown() {
    service.stop();
    deleteRecursively(tempDir);
  }

  @Test
  public void testGetAndCleanUsersImportResult() {
    UserImportResult r = new UserImportResult();
    service.importUsersProcessing = new HashMap<>();
    assertNull(service.getUsersImportResult(NOT_FOUND_ID));

    service.importUsersProcessing.put(UPLOAD_ID, r);
    assertEquals(r, service.getUsersImportResult(UPLOAD_ID));

    service.cleanUsersImportResult(UPLOAD_ID);
    assertNull(service.getUsersImportResult(UPLOAD_ID));
  }

  @Test(expected = IllegalArgumentException.class)
  public void testImportUsersUploadIdNotFound() {
    service.importUsers(NOT_FOUND_ID, TEST_USER_2, Locale.ENGLISH, URL, true);
  }

  @Test(expected = IllegalStateException.class)
  public void testImportUsersFileMissingOnDisk() {
    File nonExisting = new File(tempDir, "nope.csv");
    when(uploadResource.getStoreLocation()).thenReturn(nonExisting.getAbsolutePath());
    when(uploadService.getUploadResource("u1")).thenReturn(uploadResource);
    service.importUsers("u1", TEST_USER_2, Locale.ENGLISH, URL, true);
  }

  @Test(expected = IllegalArgumentException.class)
  public void testImportUsersEmptyFile() {
    File f = csv("empty.csv", "userName,password,enabled");
    when(uploadResource.getStoreLocation()).thenReturn(f.getAbsolutePath());
    when(uploadService.getUploadResource("u2")).thenReturn(uploadResource);
    service.importUsers("u2", TEST_USER_2, Locale.ENGLISH, URL, true);
  }

  @Test
  public void testImportUsersSyncPathSuccess() throws Exception {
    File f = csv("one.csv",
                 HEADER_LINE_1,
                 "john,Secret123,true,john@ex.com,John,Doe");
    when(uploadResource.getStoreLocation()).thenReturn(f.getAbsolutePath());
    when(uploadService.getUploadResource("u3")).thenReturn(uploadResource);

    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(null);
    doAnswer(i -> null).when(userHandler).createUser(any(User.class), eq(true));

    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    assertDoesNotThrow(() -> service.importUsers("u3", TEST_USER_2, Locale.ENGLISH, URL, true));
  }

  @Test
  public void testImportUsersHeaderBlankReturnsEarly() {
    File f = csv("blankHeader.csv", "");
    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);
    assertEquals(0, r.getProcessedCount());
  }

  @Test
  public void testImportUsersBadLineMissingUserName() throws Exception {
    File f = csv("badLine.csv",
                 HEADER_LINE_1,
                 ",Secret123,true,jane@ex.com,Jane,Doe");
    UserImportResult r = new UserImportResult();
    when(userHandler.findUserByName(anyString(), any())).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), any())).thenReturn(none);

    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);
    assertEquals(1, r.getProcessedCount());
  }

  @Test
  public void testImportUsersExistingUserUpdateAndOnboarding() throws Exception {
    File f = csv("exists.csv",
                 HEADER_LINE_2,
                 "john,Secret123,true,john@ex.com,John,Doe,true");

    User existing = mock(User.class);
    Date now = Calendar.getInstance().getTime();
    when(existing.isInternalStore()).thenReturn(true);
    when(existing.getEmail()).thenReturn("john@ex.com");
    when(existing.isEnabled()).thenReturn(true);
    when(existing.getCreatedDate()).thenReturn(now);
    when(existing.getLastLoginTime()).thenReturn(now);

    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(existing);

    when(passwordRecoveryService.sendOnboardingEmail(any(UserImpl.class),
                                                     eq(Locale.ENGLISH),
                                                     any(StringBuilder.class))).thenReturn(true);

    when(profilePropertyService.getProfileSettingByName(anyString())).thenReturn(null);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);

    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
  }

  /**
   * An existing account's stored name that a name rule refuses passes while
   * the file holds it unchanged; a changed name meets the rules, a new
   * account's names are always checked, and so is an existing account's email
   */
  @Test
  public void testImportUsersChecksOnlyAChangedNameOfAnExistingUser() throws Exception {
    File f = csv("storedNames.csv",
                 HEADER_LINE_1,
                 "john,Secret123,true,john@ex.com,J0hn,D0e",
                 "mary,Secret123,true,mary@ex.com,M4ry,Sm1th",
                 "paul,Secret123,true,paul@ex.com,P5ul,J0nes",
                 "neo,Secret123,true,neo@ex.com,N3o,Anderson",
                 "rita,Secret123,true,example,R1ta,F0x");
    User john = storedUser("J0hn", "D0e");
    User mary = storedUser("M4ry", "Sm2th");
    User paul = storedUser("P4ul", "J0nes");
    User rita = storedUser("R1ta", "F0x");
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(john);
    when(userHandler.findUserByName("mary", UserStatus.ANY)).thenReturn(mary);
    when(userHandler.findUserByName("paul", UserStatus.ANY)).thenReturn(paul);
    when(userHandler.findUserByName("rita", UserStatus.ANY)).thenReturn(rita);
    when(userHandler.findUserByName("neo", UserStatus.ANY)).thenReturn(null);
    when(profilePropertyService.getProfileSettingByName(anyString())).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(userHandler.findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertEquals(5, r.getProcessedCount());
    assertFalse(r.getErrorMessages().containsKey("john"));
    assertTrue(r.getErrorMessages().containsKey("mary"));
    assertTrue(r.getErrorMessages().containsKey("paul"));
    assertTrue(r.getErrorMessages().containsKey("neo"));
    assertTrue(r.getErrorMessages().containsKey("rita"));
    verify(userHandler).saveUser(argThat(u -> "john".equals(u.getUserName())), eq(true));
    verify(userHandler, never()).saveUser(argThat(u -> !"john".equals(u.getUserName())), anyBoolean());
  }

  /**
   * A line that gives an existing account another email ends the account's
   * password reset links, onboarding links and remember-me tokens, once the
   * new email is saved; the tokens are deleted under the login as stored
   */
  @Test
  public void testImportUsersEndsTheLinksAndTokensOfAnAccountWhoseEmailChanges() throws Exception {
    File f = csv("emailChange.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    InOrder order = inOrder(userHandler, cookieTokenService);
    order.verify(userHandler).saveUser(argThat(u -> "john.new@ex.com".equals(u.getEmail())), eq(true));
    order.verify(cookieTokenService).deleteTokensByUsernameAndType("John", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    order.verify(cookieTokenService).deleteTokensByUsernameAndType("John", CookieTokenService.ONBOARD_TOKEN);
    order.verify(cookieTokenService).deleteTokensByUsernameAndType("John", CookieTokenService.REMEMBER_ME_TOKEN);
    verify(cookieTokenService, times(3)).deleteTokensByUsernameAndType(anyString(), anyString());
  }

  /**
   * A line that gives an existing account another email ends every session
   * of the account, none kept, once the new email is saved and the links and
   * tokens are ended; the login is the stored one
   */
  @Test
  public void testImportUsersEndsEverySessionOfAnAccountWhoseEmailChanges() throws Exception {
    File f = csv("emailChangeSessions.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    InOrder order = inOrder(userHandler, cookieTokenService, sessionRevocationService);
    order.verify(userHandler).saveUser(argThat(u -> "john.new@ex.com".equals(u.getEmail())), eq(true));
    order.verify(cookieTokenService).deleteTokensByUsernameAndType("John", CookieTokenService.REMEMBER_ME_TOKEN);
    order.verify(sessionRevocationService).revokeSessions("John", null);
    verify(sessionRevocationService, times(1)).revokeSessions(anyString(), any());
  }

  /**
   * A line that changes the email of the modifier's own account keeps the
   * session captured when the import was requested: the modifier is read once
   * as the organization stores it, the line names the account under another
   * spelling than the stored one, and the logins are compared as stored
   */
  @Test
  public void testImportUsersKeepsTheCapturedSessionWhenTheModifierChangesTheirOwnEmail() throws Exception {
    File f = csv("ownEmailChange.csv", HEADER_LINE_1, "root,Secret123,true,root.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    givenTheModifierStoredAsRoot();
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName("root", UserStatus.ANY)).thenReturn(rootAccount);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, ROOT_GIVEN, Locale.ENGLISH, URL, KEPT_SESSION);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "root.new@ex.com".equals(u.getEmail())), eq(true));
    verify(sessionRevocationService).revokeSessions(ROOT_STORED, KEPT_SESSION);
    verify(sessionRevocationService, times(1)).revokeSessions(anyString(), nullable(String.class));
  }

  /**
   * A line that changes the email of another account keeps no session, the
   * session captured for the modifier staying out of its revocation
   */
  @Test
  public void testImportUsersKeepsNoSessionWhenTheEmailOfAnotherAccountChanges() throws Exception {
    File f = csv("otherEmailChange.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    givenTheModifierStoredAsRoot();
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, ROOT_GIVEN, Locale.ENGLISH, URL, KEPT_SESSION);

    assertNull(r.getErrorMessages());
    verify(sessionRevocationService).revokeSessions("John", null);
    verify(sessionRevocationService, times(1)).revokeSessions(anyString(), nullable(String.class));
  }

  /**
   * The session is kept for the line of the modifier's own account only,
   * whatever the other lines of the file, and the modifier is read once for
   * the whole import, not once per line
   */
  @Test
  public void testImportUsersDecidesTheKeptSessionLineByLineFromOneReadOfTheModifier() throws Exception {
    File f = csv("mixedEmailChanges.csv",
                 HEADER_LINE_1,
                 "john,Secret123,true,john.new@ex.com,John,Doe",
                 "root,Secret123,true,root.new@ex.com,John,Doe",
                 "mary,Secret123,true,mary.new@ex.com,Mary,Doe");
    givenAccountsHoldingTheEmail();
    givenTheModifierStoredAsRoot();
    User johnAccount = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(johnAccount);
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName("root", UserStatus.ANY)).thenReturn(rootAccount);
    User maryAccount = storedAccount("mary", "mary@ex.com", true);
    when(userHandler.findUserByName("mary", UserStatus.ANY)).thenReturn(maryAccount);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, ROOT_GIVEN, Locale.ENGLISH, URL, KEPT_SESSION);

    assertNull(r.getErrorMessages());
    InOrder order = inOrder(sessionRevocationService);
    order.verify(sessionRevocationService).revokeSessions("John", null);
    order.verify(sessionRevocationService).revokeSessions(ROOT_STORED, KEPT_SESSION);
    order.verify(sessionRevocationService).revokeSessions("mary", null);
    verify(sessionRevocationService, times(3)).revokeSessions(anyString(), nullable(String.class));
    verify(userHandler, times(1)).findUserByName(ROOT_GIVEN, UserStatus.ANY);
  }

  /**
   * A modifier that cannot be read is taken under the login as given: the
   * import goes on, and the line of the account stored under that very login
   * keeps the captured session
   */
  @Test
  public void testImportUsersTakesTheModifierAsGivenWhenItCannotBeRead() throws Exception {
    File f = csv("modifierUnreadable.csv", HEADER_LINE_1, "root,Secret123,true,root.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    when(userHandler.findUserByName(ROOT_STORED, UserStatus.ANY)).thenThrow(new IllegalStateException("store down"));
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName("root", UserStatus.ANY)).thenReturn(rootAccount);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, ROOT_STORED, Locale.ENGLISH, URL, KEPT_SESSION);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "root.new@ex.com".equals(u.getEmail())), eq(true));
    verify(sessionRevocationService).revokeSessions(ROOT_STORED, KEPT_SESSION);
  }

  /**
   * An import with no session captured, none or a blank one, keeps no session
   * of any account, the modifier's own included
   */
  @Test
  public void testImportUsersKeepsNoSessionWhenNoneWasCaptured() throws Exception {
    givenAccountsHoldingTheEmail();
    givenTheModifierStoredAsRoot();
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName("root", UserStatus.ANY)).thenReturn(rootAccount);
    File f = csv("ownEmailChangeNoSession.csv", HEADER_LINE_1, "root,Secret123,true,root.new@ex.com,John,Doe");

    service.importUsers(f.getAbsolutePath(), new UserImportResult(), ROOT_GIVEN, Locale.ENGLISH, URL);
    service.importUsers(f.getAbsolutePath(), new UserImportResult(), ROOT_GIVEN, Locale.ENGLISH, URL, null);
    service.importUsers(f.getAbsolutePath(), new UserImportResult(), ROOT_GIVEN, Locale.ENGLISH, URL, " ");

    verify(sessionRevocationService, times(3)).revokeSessions(ROOT_STORED, null);
    verify(sessionRevocationService, times(3)).revokeSessions(anyString(), nullable(String.class));
  }

  /**
   * An import requested with a session, synchronous or in the background,
   * hands it to the lines: the session of the modifier goes on in both, the
   * background one running after the request that captured it, so that the
   * id may name a session that has ended since. The five-argument entry
   * point keeps none.
   */
  @Test
  public void testImportUsersHandsTheCapturedSessionToTheLinesOnBothPaths() throws Exception {
    File f = csv("ownEmailChangeEntryPoints.csv", HEADER_LINE_1, "root,Secret123,true,root.new@ex.com,John,Doe");
    when(uploadResource.getStoreLocation()).thenReturn(f.getAbsolutePath());
    when(uploadService.getUploadResource("entry")).thenReturn(uploadResource);
    givenAccountsHoldingTheEmail();
    givenTheModifierStoredAsRoot();
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName("root", UserStatus.ANY)).thenReturn(rootAccount);
    // The transactional wrapper of the background path is woven: the aspect
    // finds a container bound to the thread through the stubbed context, so
    // that the wrapper runs as it does in the container
    try (MockedStatic<ExoContainerContext> context = mockStatic(ExoContainerContext.class);
         MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
      context.when(ExoContainerContext::getCurrentContainer).thenReturn(mock(ExoContainer.class));

      service.importUsers("entry", ROOT_GIVEN, Locale.ENGLISH, URL, true, KEPT_SESSION);
      verify(sessionRevocationService, times(1)).revokeSessions(ROOT_STORED, KEPT_SESSION);

      service.importUsers("entry", ROOT_GIVEN, Locale.ENGLISH, URL, false, "background-session");
      verify(sessionRevocationService, times(1)).revokeSessions(ROOT_STORED, "background-session");

      service.importUsers("entry", ROOT_GIVEN, Locale.ENGLISH, URL, true);
      service.importUsers("entry", ROOT_GIVEN, Locale.ENGLISH, URL, false);
    }
    verify(sessionRevocationService, times(2)).revokeSessions(ROOT_STORED, null);
    verify(sessionRevocationService, times(4)).revokeSessions(anyString(), nullable(String.class));
  }

  /**
   * A sessions revocation that fails is logged and does not fail the import
   * of the line: the account stays saved with its new email, its links and
   * tokens end, and its profile is still updated
   */
  @Test
  public void testImportUsersGoesOnWhenTheSessionsRevocationFails() throws Exception {
    File f = csv("revocationFails.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);
    doThrow(new IllegalStateException("sessions store down")).when(sessionRevocationService).revokeSessions("john", null);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "john.new@ex.com".equals(u.getEmail())), eq(true));
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.REMEMBER_ME_TOKEN);
    verify(sessionRevocationService).revokeSessions("john", null);
    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
  }

  /**
   * A line that keeps the stored email deletes nothing, and the account is
   * saved as before
   */
  @Test
  public void testImportUsersKeepsTheLinksAndTokensWhenTheEmailIsKept() throws Exception {
    File f = csv("emailKept.csv", HEADER_LINE_1, "john,Secret123,true,john@ex.com,Johnny,Doe");
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "Johnny".equals(u.getFirstName())), eq(true));
    verify(userHandler, never()).findUsersByQuery(any(Query.class), any());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(anyString(), anyString());
    verifyNoInteractions(sessionRevocationService);
  }

  /**
   * A line a rule refuses is not written, and deletes nothing
   */
  @Test
  public void testImportUsersKeepsTheLinksAndTokensOfARefusedLine() throws Exception {
    File f = csv("emailRefused.csv", HEADER_LINE_1, "john,Secret123,true,example,John,Doe");
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertTrue(r.getErrorMessages().containsKey("john"));
    verify(userHandler, never()).saveUser(any(User.class), anyBoolean());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(anyString(), anyString());
    verifyNoInteractions(sessionRevocationService);
  }

  /**
   * A deletion that fails does not stop the others nor the import of the line
   */
  @Test
  public void testImportUsersGoesOnWhenADeletionFails() throws Exception {
    File f = csv("deletionFails.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);
    doThrow(new IllegalStateException("store down")).when(cookieTokenService)
                                                    .deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    doThrow(new IllegalStateException("store down")).when(cookieTokenService)
                                                    .deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.REMEMBER_ME_TOKEN);
    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
  }

  /**
   * A save the store reports as failed is reported on the line, and the
   * links and tokens end all the same: the store commits around its
   * listeners, so a failure they raise may follow a stored email
   */
  @Test
  public void testImportUsersEndsTheLinksWhenTheStoreReportsAFailedSave() throws Exception {
    File f = csv("saveFails.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);
    doThrow(new IllegalStateException("listener failed")).when(userHandler).saveUser(any(User.class), eq(true));

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertTrue(r.getErrorMessages().get("john").startsWith("UPDATE_USER_ERROR:"));
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.REMEMBER_ME_TOKEN);
    verify(sessionRevocationService).revokeSessions("john", null);
  }

  /**
   * The links, tokens and sessions of an account whose email changes end after
   * the write and after the commit that follows it, in that order
   */
  @Test
  public void testImportUsersEndsTheLinksAndSessionsAfterTheCommit() throws Exception {
    File f = csv("emailChangeOrder.csv", HEADER_LINE_1, "john,Secret123,true,john.new@ex.com,John,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);
    List<String> events = recordWriteAndEnds();

    UserImportResult r = new UserImportResult();
    try (MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
      lifeCycle.when(() -> RequestLifeCycle.restartTransaction()).thenAnswer(invocation -> {
        events.add(COMMIT_EVENT);
        return null;
      });
      service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);
    }

    assertNull(r.getErrorMessages());
    assertEquals(expectedEventsOfAnEmailChange(), events.stream().limit(expectedEventsOfAnEmailChange().size()).toList());
  }

  /**
   * A failure to restart the transactions of the request, after the write of
   * an account whose email changes, does not keep the links, tokens and
   * sessions of the account from ending: they end once, after the restart, in
   * the same order, and the import goes on with the next line
   */
  @Test
  public void testImportUsersEndsTheLinksAndSessionsWhenTheRestartFails() throws Exception {
    File f = csv("emailChangeRestartFails.csv",
                 HEADER_LINE_1,
                 "john,Secret123,true,john.new@ex.com,John,Doe",
                 "mary,Secret123,true,mary@ex.com,Mary,Doe");
    givenAccountsHoldingTheEmail();
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);
    User secondStored = storedAccount("mary", "mary@ex.com", true);
    when(userHandler.findUserByName("mary", UserStatus.ANY)).thenReturn(secondStored);
    List<String> events = recordWriteAndEnds();

    UserImportResult r = new UserImportResult();
    try (MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
      lifeCycle.when(() -> RequestLifeCycle.restartTransaction()).thenAnswer(invocation -> {
        events.add(COMMIT_EVENT);
        throw new IllegalStateException("restart failed");
      }).thenAnswer(invocation -> {
        events.add(COMMIT_EVENT);
        return null;
      });
      service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);
    }

    assertEquals(expectedEventsOfAnEmailChange(), events.stream().limit(expectedEventsOfAnEmailChange().size()).toList());
    verify(cookieTokenService, times(3)).deleteTokensByUsernameAndType(eq("John"), anyString());
    verify(sessionRevocationService, times(1)).revokeSessions("John", null);
    verify(userHandler).saveUser(argThat(u -> "mary@ex.com".equals(u.getEmail())), eq(true));
  }

  /**
   * The email of an account synchronized from a directory is changed in the
   * directory: a line that gives it another email is reported in error and
   * nothing of the line is written, memberships and profile included, even
   * when another account holds that email
   */
  @Test
  public void testImportUsersRefusesANewEmailForADirectoryAccount() throws Exception {
    File f = csv("directoryEmail.csv", HEADER_LINE_1 + ",groups", "john,Secret123,true,john.new@ex.com,Johnny,Doe,/platform/users");
    givenAccountsHoldingTheEmail("mary");
    User stored = storedAccount("john", "john@ex.com", false);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertEquals("EMAIL:EXTERNAL_STORE", r.getErrorMessages().get("john"));
    verify(userHandler, never()).saveUser(any(User.class), anyBoolean());
    verify(userHandler, never()).setEnabled(anyString(), anyBoolean(), anyBoolean());
    verify(identityManager, never()).updateProfile(any(Profile.class), anyString(), anyBoolean());
    verify(membershipHandler, never()).linkMembership(any(User.class), any(Group.class), any(), anyBoolean());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(anyString(), anyString());
    verifyNoInteractions(sessionRevocationService);
  }

  /**
   * A line that writes a directory account's email in another letter case
   * names the same address: it is imported, and since the stored value
   * changes, the links and tokens end as for any email change
   */
  @Test
  public void testImportUsersUpdatesADirectoryAccountWhoseEmailChangesCaseOnly() throws Exception {
    File f = csv("directoryCase.csv", HEADER_LINE_1, "john,Secret123,true,John@Ex.com,Johnny,Doe");
    User stored = storedAccount("john", "john@ex.com", false);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "John@Ex.com".equals(u.getEmail())), eq(true));
    verify(cookieTokenService, times(3)).deleteTokensByUsernameAndType(eq("john"), anyString());
  }

  /**
   * A line that keeps a directory account's email is imported as before: no
   * error, and no link nor token ends
   */
  @Test
  public void testImportUsersUpdatesADirectoryAccountThatKeepsItsEmail() throws Exception {
    File f = csv("directoryKept.csv", HEADER_LINE_1, "john,Secret123,true,john@ex.com,Johnny,Doe");
    User stored = storedAccount("john", "john@ex.com", false);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "Johnny".equals(u.getFirstName())), eq(true));
    verify(userHandler, never()).findUsersByQuery(any(Query.class), any());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(anyString(), anyString());
    verifyNoInteractions(sessionRevocationService);
  }

  /**
   * A line that gives an existing account the email of another account is
   * reported in error, as a new account's line is, and nothing of it is
   * written, memberships and profile included, nor deleted
   */
  @Test
  public void testImportUsersRefusesAnEmailHeldByAnotherAccount() throws Exception {
    File f = csv("emailHeld.csv", HEADER_LINE_1 + ",groups", "john,Secret123,true,mary@ex.com,Johnny,Doe,/platform/users");
    givenAccountsHoldingTheEmail("mary");
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertEquals("EMAIL:ALREADY_EXISTS", r.getErrorMessages().get("john"));
    verify(userHandler, never()).saveUser(any(User.class), anyBoolean());
    verify(userHandler, never()).setEnabled(anyString(), anyBoolean(), anyBoolean());
    verify(identityManager, never()).updateProfile(any(Profile.class), anyString(), anyBoolean());
    verify(membershipHandler, never()).linkMembership(any(User.class), any(Group.class), any(), anyBoolean());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(anyString(), anyString());
    verifyNoInteractions(sessionRevocationService);
  }

  /**
   * The account itself holding the new email, as a change of case does, is
   * not another account: the line is imported and the links end
   */
  @Test
  public void testImportUsersAcceptsAnEmailOnlyTheAccountItselfHolds() throws Exception {
    File f = csv("emailCase.csv", HEADER_LINE_1, "john,Secret123,true,John@ex.com,John,Doe");
    givenAccountsHoldingTheEmail("john");
    User stored = storedAccount("john", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "John@ex.com".equals(u.getEmail())), eq(true));
    verify(cookieTokenService, times(3)).deleteTokensByUsernameAndType(eq("john"), anyString());
  }

  /**
   * The store finds an account whatever the case of the login asked, and the
   * accounts found by an email carry their stored login, which may hold
   * capitals that the login rules refuse in a line: a line spelling the login
   * otherwise than the stored one, and the email in another case, is not
   * given the email of another account
   */
  @Test
  public void testImportUsersAcceptsAnEmailOnlyTheAccountItselfHoldsWhateverTheCaseOfItsLogin() throws Exception {
    File f = csv("emailLoginCase.csv", HEADER_LINE_1, "john,Secret123,true,John@ex.com,John,Doe");
    givenAccountsHoldingTheEmail("John");
    User stored = storedAccount("John", "john@ex.com", true);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(stored);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    assertNull(r.getErrorMessages());
    verify(userHandler).saveUser(argThat(u -> "John@ex.com".equals(u.getEmail())), eq(true));
    verify(cookieTokenService, times(3)).deleteTokensByUsernameAndType(eq("John"), anyString());
  }

  /**
   * The token service is the remember-me one: the services extending it are
   * beans of the same type, and the kernel names its beans after their key
   */
  @Test
  public void testTheRememberMeTokenServiceIsInjected() throws Exception {
    Qualifier qualifier = UserImportService.class.getDeclaredField("cookieTokenService").getAnnotation(Qualifier.class);
    assertNotNull(qualifier);
    assertEquals(CookieTokenService.class.getName(), qualifier.value());
  }

  /**
   * Records, in the order they happen, the write of the account and the
   * deletions and revocation that end its links, tokens and sessions
   */
  private List<String> recordWriteAndEnds() throws Exception {
    List<String> events = new ArrayList<>();
    doAnswer(invocation -> {
      events.add(WRITE_EVENT);
      return null;
    }).when(userHandler).saveUser(any(User.class), eq(true));
    doAnswer(invocation -> {
      events.add("links:" + invocation.getArgument(1));
      return null;
    }).when(cookieTokenService).deleteTokensByUsernameAndType(anyString(), anyString());
    doAnswer(invocation -> {
      events.add(END_SESSIONS);
      return null;
    }).when(sessionRevocationService).revokeSessions(anyString(), any());
    return events;
  }

  private List<String> expectedEventsOfAnEmailChange() {
    return List.of(WRITE_EVENT,
                   COMMIT_EVENT,
                   "links:" + CookieTokenService.FORGOT_PASSWORD_TOKEN,
                   "links:" + CookieTokenService.ONBOARD_TOKEN,
                   "links:" + CookieTokenService.REMEMBER_ME_TOKEN,
                   END_SESSIONS);
  }

  /**
   * The modifier of the import, authenticated as "ROOT", is stored as "Root"
   */
  private void givenTheModifierStoredAsRoot() throws Exception {
    User rootAccount = storedAccount(ROOT_STORED, "root@ex.com", true);
    when(userHandler.findUserByName(ROOT_GIVEN, UserStatus.ANY)).thenReturn(rootAccount);
  }

  /**
   * The accounts the user handler finds holding the email of the line: none,
   * or the given logins
   */
  private void givenAccountsHoldingTheEmail(String... logins) throws Exception {
    User[] holders = new User[logins.length];
    for (int i = 0; i < logins.length; i++) {
      holders[i] = mock(User.class);
      when(holders[i].getUserName()).thenReturn(logins[i]);
    }
    ListAccess<User> found = mock(ListAccess.class);
    when(found.getSize()).thenReturn(holders.length);
    when(found.load(0, 1)).thenReturn(holders);
    when(userHandler.findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(found);
  }

  private User storedAccount(String login, String email, boolean internalStore) {
    User stored = storedUser("John", "Doe");
    when(stored.getUserName()).thenReturn(login);
    when(stored.getEmail()).thenReturn(email);
    when(stored.isInternalStore()).thenReturn(internalStore);
    return stored;
  }

  private User storedUser(String firstName, String lastName) {
    User stored = mock(User.class);
    Date now = Calendar.getInstance().getTime();
    when(stored.isInternalStore()).thenReturn(true);
    when(stored.getFirstName()).thenReturn(firstName);
    when(stored.getLastName()).thenReturn(lastName);
    when(stored.isEnabled()).thenReturn(true);
    when(stored.getCreatedDate()).thenReturn(now);
    when(stored.getLastLoginTime()).thenReturn(now);
    return stored;
  }

  @Test
  public void testImportUsersEmailAlreadyExistsCreateRejected() throws Exception {
    File f = csv("dupemail.csv",
                 HEADER_LINE_1,
                 "alice,Secret123,true,dup@ex.com,Alice,Smith");

    when(userHandler.findUserByName("alice", UserStatus.ANY)).thenReturn(null);

    ListAccess<User> one = mock(ListAccess.class);
    when(one.getSize()).thenReturn(1);
    User other = mock(User.class);
    when(other.getUserName()).thenReturn("bob");
    when(one.load(0, 1)).thenReturn(new User[] { other });
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(one);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);
    assertEquals(1, r.getProcessedCount());
  }

  @Test
  public void testImportUsersNewUserCreatedEnabledFlag() throws Exception {
    File f = csv("create.csv",
                 HEADER_LINE_1,
                 "neo,Secret123,false,neo@ex.com,Neo,Anderson");

    when(userHandler.findUserByName("neo", UserStatus.ANY)).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);

    verify(userHandler).createUser(any(User.class), eq(true));
    verify(userHandler).setEnabled("neo", false, true);
  }

  @Test
  public void testUpdateUserProfilePropertiesObjectNotFoundWarn() throws Exception {
    when(identityManager.getOrCreateUserIdentity(TEST_USER_1)).thenReturn(null);

    File f = csv("profile_notfound.csv",
                 HEADER_LINE_3,
                 "ghost,Secret123,true,g@e.com,Gh,Ost,hello");

    when(userHandler.findUserByName(TEST_USER_1, UserStatus.ANY)).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    UserImportResult r = new UserImportResult();
    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 r,
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  @Test
  public void testComputeFieldsWarnings() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName("phones");
    parent.setMultiValued(true);
    parent.setHasChildProperties(true);

    when(profilePropertyService.getProfileSettingByName("unknown")).thenReturn(null);
    when(profilePropertyService.getProfileSettingByName("phones")).thenReturn(parent);
    when(profilePropertyService.getProfileSettingByName("child")).thenReturn(null);
    ProfilePropertySetting profilePropertySetting = new ProfilePropertySetting();
    profilePropertySetting.setPropertyName("customMulti");
    profilePropertySetting.setMultiValued(true);
    when(profilePropertyService.getProfileSettingByName("customMulti")).thenReturn(profilePropertySetting);

    File f = csv("headers.csv",
                 "userName,unknown,phones,phones.child,customMulti,emails.too.many.parents,email",
                 "john,,,,,,john@ex.com");

    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(null);

    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(),
                        r,
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);
    assertEquals(1, r.getProcessedCount());
  }

  @Test(expected = IllegalAccessException.class)
  public void testUpdateProfileFieldNotEditable() throws IllegalAccessException, IOException {
    ProfilePropertySetting s = new ProfilePropertySetting();
    s.setPropertyName(COMPANY_PROP);
    s.setEditable(false);
    when(profilePropertyService.getProfileSettingByName(COMPANY_PROP)).thenReturn(s);
    org.exoplatform.services.security.Identity identity = mock(org.exoplatform.services.security.Identity.class);
    when(userAcl.getUserIdentity(TEST_USER_2)).thenReturn(identity);
    when(identity.isMemberOf(userAcl.getAdminGroups())).thenReturn(false); 
    
    service.updateProfileField(profile,
                               COMPANY_PROP,
                               COMPANY_VALUE,
                               false,
                               TEST_USER_2);
  }

  @Test(expected = IllegalAccessException.class)
  public void testUpdateProfileFieldReservedExternal() throws IllegalAccessException, IOException {
    when(profilePropertyService.getProfileSettingByName(Profile.EXTERNAL)).thenReturn(null);
    service.updateProfileField(profile,
                               Profile.EXTERNAL,
                               "true",
                               false,
                               TEST_USER_2);
  }

  /**
   * Makes {@link #TEST_USER_2} an administrator, or not.
   *
   * @param administrator whether the modifier is an administrator
   */
  private void mockAdministrator(boolean administrator) {
    org.exoplatform.services.security.Identity aclIdentity = mock(org.exoplatform.services.security.Identity.class);
    when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    when(userAcl.getUserIdentity(TEST_USER_2)).thenReturn(aclIdentity);
    when(aclIdentity.isMemberOf("/platform/administrators")).thenReturn(administrator);
  }

  /**
   * The account kind is never written by an import, whoever runs it.
   */
  @Test
  public void testUpdateProfileFieldReservedAccountKind() throws IOException {
    mockAdministrator(true);
    assertThrows(IllegalAccessException.class,
                 () -> service.updateProfileField(profile, Profile.ACCOUNT_KIND, "bot", false, TEST_USER_2));
    verify(profile, never()).setProperty(eq(Profile.ACCOUNT_KIND), any());
  }

  /**
   * A CSV row carrying an account kind column, even one an administrator
   * declared as a profile property, is refused: the property is not written
   * and the row gets a warning.
   */
  @Test
  public void testImportUsersRowWithAccountKindColumnIsRejected() throws Exception {
    ProfilePropertySetting kindSetting = new ProfilePropertySetting();
    kindSetting.setPropertyName(Profile.ACCOUNT_KIND);
    kindSetting.setEditable(true);
    when(profilePropertyService.getProfileSettingByName(anyString())).thenReturn(null);
    when(profilePropertyService.getProfileSettingByName(Profile.ACCOUNT_KIND)).thenReturn(kindSetting);
    User existing = mock(User.class);
    Date now = Calendar.getInstance().getTime();
    when(existing.isInternalStore()).thenReturn(true);
    when(existing.getEmail()).thenReturn("john@ex.com");
    when(existing.isEnabled()).thenReturn(true);
    when(existing.getCreatedDate()).thenReturn(now);
    when(existing.getLastLoginTime()).thenReturn(now);
    when(userHandler.findUserByName("john", UserStatus.ANY)).thenReturn(existing);

    File f = csv("kind.csv",
                 HEADER_LINE_5 + "," + Profile.ACCOUNT_KIND,
                 "john,john@ex.com,John,Doe,bot");
    UserImportResult r = new UserImportResult();
    service.importUsers(f.getAbsolutePath(), r, TEST_USER_2, Locale.ENGLISH, URL);

    verify(profile, never()).setProperty(eq(Profile.ACCOUNT_KIND), any());
    assertNotNull(r.getWarnMessages());
    assertTrue(r.getWarnMessages().get("john").stream().anyMatch(m -> m.contains("ACCOUNT_KIND")));
  }

  /**
   * A non-administrator cannot change a property an account kind keeps for
   * administrators on an account of that kind.
   */
  @Test
  public void testUpdateProfileFieldAdminOnlyPropertyOfKindRefusedToNonAdministrator() throws Exception {
    mockBotProfile(true);
    mockAdministrator(false);
    assertThrows(IllegalAccessException.class,
                 () -> service.updateProfileField(profile, Profile.MANAGER, "root", false, TEST_USER_2));
    verify(profile, never()).setProperty(eq(Profile.MANAGER), any());
  }

  /**
   * An administrator changes a property an account kind keeps for
   * administrators on an account of that kind.
   */
  @Test
  public void testUpdateProfileFieldAdminOnlyPropertyOfKindAllowedToAdministrator() throws Exception {
    mockBotProfile(true);
    mockAdministrator(true);
    service.updateProfileField(profile, Profile.MANAGER, "root", false, TEST_USER_2);
    verify(profile).setProperty(Profile.MANAGER, "root");
  }

  /**
   * A non-administrator changes that property on a profile that is not an
   * account of the kind, as before.
   */
  @Test
  public void testUpdateProfileFieldAdminOnlyPropertyOfOtherProfileAllowedToNonAdministrator() throws Exception {
    mockBotProfile(false);
    mockAdministrator(false);
    service.updateProfileField(profile, Profile.MANAGER, "root", false, TEST_USER_2);
    verify(profile).setProperty(Profile.MANAGER, "root");
  }

  /**
   * Gives the service a {@code bot} account kind keeping the manager for
   * administrators, and makes the mocked profile a member of its group, or
   * not.
   *
   * @param bot whether the profile's user is a member of the bots group
   */
  private void mockBotProfile(boolean bot) throws Exception {
    accountKindService = new AccountKindService(organizationService, userAcl, List.of(new AccountKindPlugin() {
      /**
       * @return the {@code bot} kind
       */
      @Override
      public String getKind() {
        return "bot";
      }

      /**
       * @return the bots group
       */
      @Override
      public String getGroupId() {
        return "/platform/bots";
      }

      /**
       * @return the manager
       */
      @Override
      public Set<String> getAdminOnlyProperties() {
        return Set.of(Profile.MANAGER);
      }
    }));
    service.setAccountKindService(accountKindService);
    Identity identity = mock(Identity.class);
    when(identity.getRemoteId()).thenReturn(TEST_USER_1);
    when(profile.getIdentity()).thenReturn(identity);
    when(membershipHandler.findMembershipsByUserAndGroup(TEST_USER_1, "/platform/bots"))
      .thenReturn(bot ? List.of(mock(Membership.class)) : List.of());
  }

  @Test(expected = IllegalAccessException.class)
  public void testUpdateProfileFieldReservedUsername() throws IllegalAccessException, IOException {
    service.updateProfileField(profile,
                               Profile.USERNAME,
                               "john",
                               false,
                               TEST_USER_2);
  }

  @Test(expected = IllegalStateException.class)
  public void testUpdateProfileFieldAvatarUploadMissing() throws IllegalAccessException, IOException {
    when(uploadService.getUploadResource("nope")).thenReturn(null);
    service.updateProfileField(profile,
                               Profile.AVATAR,
                               "nope",
                               false,
                               TEST_USER_2);
  }

  @Test
  public void testUpdateProfileFieldAvatarSuccess() throws IllegalAccessException, IOException {
    File f = csv("avatar.bin", "content");
    UploadResource ur = mock(UploadResource.class);
    when(ur.getStoreLocation()).thenReturn(f.getAbsolutePath());
    when(ur.getFileName()).thenReturn("pic.png");
    when(ur.getMimeType()).thenReturn("image/png");
    when(uploadService.getUploadResource("up1")).thenReturn(ur);

    service.updateProfileField(profile,
                               Profile.AVATAR,
                               "up1",
                               true,
                               TEST_USER_2);

    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
    verify(uploadService).removeUploadResource("up1");
  }

  @Test
  public void testUpdateProfileFieldBannerSuccess() throws IllegalAccessException, IOException {
    File f = csv("banner.bin", "content");
    UploadResource ur = mock(UploadResource.class);
    when(ur.getStoreLocation()).thenReturn(f.getAbsolutePath());
    when(ur.getFileName()).thenReturn("ban.png");
    when(ur.getMimeType()).thenReturn("image/png");
    when(uploadService.getUploadResource("up2")).thenReturn(ur);

    service.updateProfileField(profile,
                               Profile.BANNER,
                               "up2",
                               true,
                               TEST_USER_2);

    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
    verify(uploadService).removeUploadResource("up2");
  }

  @Test
  public void testUpdateProfileFieldSimpleProperty() throws IllegalAccessException, IOException {
    when(profilePropertyService.getProfileSettingByName("department")).thenReturn(null);
    service.updateProfileField(profile,
                               "department",
                               "R&D",
                               true,
                               TEST_USER_2);
    verify(identityManager, atLeastOnce()).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
  }

  @Test
  public void testSendOnBoardingEmailFalseNoUpdate() throws Exception {
    when(passwordRecoveryService.sendOnboardingEmail(any(UserImpl.class), any(Locale.class), any(StringBuilder.class)))
                                                                                                                       .thenReturn(false);

    File f = csv("onboard2.csv",
                 HEADER_LINE_2,
                 "sam,Secret123,true,sam@ex.com,Sam,S, true");

    when(userHandler.findUserByName("sam", UserStatus.ANY)).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    UserImportResult r = new UserImportResult();
    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 r,
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  @Test
  public void testAddUserMembershipsWarningsForMissingGroupAndMembershipType() throws Exception {
    File f = csv("memberships_warn.csv",
                 "userName,password,enabled,email,firstName,lastName,groups",
                 "mia,Secret123,true,mia@ex.com,Mia,M, manager:/unknown;ghost:/g");

    when(userHandler.findUserByName("mia", UserStatus.ANY)).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    when(groupHandler.findGroupById("/unknown")).thenReturn(null);
    Group g = mock(Group.class);
    when(groupHandler.findGroupById("/g")).thenReturn(g);
    when(membershipTypeHandler.findMembershipType(TEST_USER_1)).thenReturn(null);

    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 new UserImportResult(),
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  @Test
  public void testValidateUserPasswordMissingUsesNoPasswordValidators() throws Exception {
    File f = csv("validators.csv",
                 HEADER_LINE_5,
                 "val,valid@ex.com,V,Alid");
    when(userHandler.findUserByName("val", UserStatus.ANY)).thenReturn(null);
    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);
    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 new UserImportResult(),
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  @Test
  public void testSaveProfileSuccess() throws ObjectNotFoundException, IllegalAccessException, IOException {
    Map<String, Object> props = new HashMap<>();
    props.put("aboutMe", "Hello");
    service.saveProfile("john",
                        props,
                        TEST_USER_2);
    verify(identityManager).updateProfile(any(Profile.class), eq(TEST_USER_2), eq(true));
  }

  @Test
  public void testEmailAlreadyExistsZeroOrSameUserFalse() throws Exception {
    File f = csv("email_none.csv",
                 HEADER_LINE_4,
                 "tom,Secret123,tom@ex.com,Tom,M");
    when(userHandler.findUserByName("tom", UserStatus.ANY)).thenReturn(null);

    ListAccess<User> none = mock(ListAccess.class);
    when(none.getSize()).thenReturn(0);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(none);

    service.importUsers(f.getAbsolutePath(),
                        new UserImportResult(),
                        TEST_USER_2,
                        Locale.ENGLISH,
                        URL);

    ListAccess<User> oneSame = mock(ListAccess.class);
    when(oneSame.getSize()).thenReturn(1);
    User same = mock(User.class);
    when(same.getUserName()).thenReturn("tom");
    when(oneSame.load(0, 1)).thenReturn(new User[] { same });
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(oneSame);

    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 new UserImportResult(),
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  @Test
  public void testEmailAlreadyExistsMultipleTrue() throws Exception {
    File f = csv("email_many.csv",
                 HEADER_LINE_4,
                 "tina,Secret123,tina@ex.com,Tina,N");
    when(userHandler.findUserByName("tina", UserStatus.ANY)).thenReturn(null);

    ListAccess<User> listAccess = mock(ListAccess.class);
    when(listAccess.getSize()).thenReturn(2);
    when(organizationService.getUserHandler().findUsersByQuery(any(Query.class), eq(UserStatus.ANY))).thenReturn(listAccess);

    assertDoesNotThrow(() -> service.importUsers(f.getAbsolutePath(),
                                                 new UserImportResult(),
                                                 TEST_USER_2,
                                                 Locale.ENGLISH,
                                                 URL));
  }

  private static void deleteRecursively(File f) {
    if (f == null || !f.exists()) {
      return;
    }
    if (f.isDirectory()) {
      for (File c : Objects.requireNonNull(f.listFiles())) {
        deleteRecursively(c);
      }
    }
    try {
      Files.deleteIfExists(Path.of(f.getAbsolutePath()));
    } catch (IOException e) {
      f.deleteOnExit();
    }
  }

  @SneakyThrows
  private File csv(String name, String... lines) {
    File file = new File(tempDir, name);
    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    return file;
  }
}
