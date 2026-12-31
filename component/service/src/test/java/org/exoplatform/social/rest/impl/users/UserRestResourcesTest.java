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
package org.exoplatform.social.rest.impl.users;

import io.meeds.portal.plugin.AclPlugin;
import io.meeds.portal.security.service.SessionRevocationService;
import io.meeds.social.core.identity.model.UserImportResult;
import io.meeds.social.organizationalunit.plugin.GroupAclPlugin;
import io.meeds.social.core.identity.plugin.TestAccountKindPlugin;
import io.meeds.social.core.identity.model.UserExportFilter;
import io.meeds.social.core.identity.model.UserExportResult;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.model.MembershipChange;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import io.meeds.social.core.identity.service.UserExportService;
import io.meeds.social.core.identity.service.AccountKindService;
import io.meeds.social.core.identity.service.UserImportService;
import io.meeds.social.security.plugin.EmailChangeOtpPlugin;
import io.meeds.web.security.plugin.OtpPlugin;
import io.meeds.social.core.profileproperty.constant.ProfileFormKind;
import io.meeds.social.core.profileproperty.exception.ProfileFormFieldException;
import io.meeds.social.core.profileproperty.service.ProfileFormFieldService;
import io.meeds.web.security.service.OtpService;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.ws.rs.core.MultivaluedMap;

import org.apache.commons.lang3.StringUtils;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.ws.frameworks.cometd.ContinuationService;
import org.json.JSONArray;
import org.json.JSONObject;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import org.mortbay.cometd.continuation.EXoContinuationBayeux;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.commons.utils.IOUtil;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.component.ComponentRequestLifecycle;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.rest.UserAccountConfirmation;
import org.exoplatform.portal.rest.UserAccountConfirmationSettings;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserEventListener;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.services.rest.impl.MultivaluedMapImpl;
import org.exoplatform.services.thumbnail.ImageResizeService;
import org.exoplatform.services.thumbnail.ImageThumbnailService;
import org.exoplatform.services.user.UserStateService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.IdentityWithRelationship;
import org.exoplatform.social.core.profile.ProfileLifeCycleEvent;
import org.exoplatform.social.core.profile.ProfileListener;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileSearchConnector;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.jpa.storage.RDBMSIdentityStorageImpl;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.RelationshipManager;
import org.exoplatform.social.core.mock.MockUploadService;
import org.exoplatform.social.core.model.ProfileLabel;
import org.exoplatform.social.core.profilelabel.ProfileLabelService;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertyOption;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.profileproperty.storage.ProfileSettingStorage;
import org.exoplatform.social.core.jpa.storage.dao.jpa.ProfilePropertyOptionDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.ProfilePropertySettingDAO;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.services.security.ConversationRegistry;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.identity.ProfileFilterListAccess;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.rest.api.ErrorResource;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.rest.entity.ProfileEntity;
import org.exoplatform.social.rest.entity.ProfileFormFieldErrorEntity;
import org.exoplatform.social.rest.entity.ProfilePropertySettingEntity;
import org.exoplatform.social.rest.impl.user.UserRest;
import org.exoplatform.social.service.test.AbstractResourceTest;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.exoplatform.web.login.recovery.PasswordRecoveryService;
import org.exoplatform.web.security.security.CookieTokenService;
import org.exoplatform.web.security.security.OnboardingTokenService;
import org.exoplatform.web.security.security.RemindPasswordTokenService;
import org.exoplatform.services.organization.UserProfileHandler;
import org.exoplatform.services.organization.UserProfile;
import java.util.Locale;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.organization.idm.UserImpl;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import org.exoplatform.services.organization.idm.cache.CacheableUserHandlerImpl;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.api.RestUtils;
import org.exoplatform.social.rest.entity.OnboardingEmailEntity;
import org.exoplatform.portal.Constants;
import org.exoplatform.ws.frameworks.cometd.ContinuationService;
import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import javax.imageio.ImageIO;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.MultivaluedMap;
import javax.ws.rs.core.Response;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.Assert.assertNotEquals;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class UserRestResourcesTest extends AbstractResourceTest {

  private static final String          CONTACT_LINES               = "contact-lines";
  private static final String          FORM_FIELDS_VALIDATION = "/v1/social/users/form-fields/validate";

  private ProfilePropertyService       profilePropertyService;

  private ProfileLabelService          profileLabelService;

  private UserACL                      userACL;

  private OtpService                   otpService;

  private CookieTokenService           cookieTokenService;

  private RemindPasswordTokenService   remindPasswordTokenService;

  private OnboardingTokenService       onboardingTokenService;

  private SessionRevocationService     sessionRevocationService;

  private UserRest                     userRest;

  private final AtomicBoolean          emailChangeSendLocked  = new AtomicBoolean();

  private final List<String>           emailChangeCodesSentTo = new ArrayList<>();

  private RelationshipManager          relationshipManager;

  private SpaceService                 spaceService;

  private OrganizationService          organizationService;

  private ContinuationService          continuationService;

  private EXoContinuationBayeux        eXoContinuationBayeux;

  private UserStateService             userStateService;

  private MockUploadService            uploadService;

  private UserExportService            userExportService;

  private UserImportService            userImportService;

  private AccountKindService           accountKindService;

  private ImageThumbnailService        imageThumbnailService;

  private PasswordRecoveryService      passwordRecoveryService;

  private LocaleConfigService          localeConfigService;

  private SettingService               settingService;

  private Identity                     rootIdentity;

  private Identity                     johnIdentity;

  private Identity                     maryIdentity;

  private Identity                     demoIdentity;
  
  private SettingService               settingsService;

  private List<ProfilePropertySetting> tearDownProfilePropertyList = new ArrayList<>();

  private Set<String>                  aclSessionUsers             = new HashSet<>();

  private Set<String>                  externalsSessionUsers       = new HashSet<>();

  private UserAccountConfirmationSettings confirmationSettings;

  private ProfilePropertyService       profilePropertyServiceSpy;

  private ProfileFormFieldService      profileFormFieldService;

  @Override
  public void setUp() throws Exception {
    super.setUp();

    System.setProperty("gatein.email.domain.url", "localhost:8080");

    profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    profileLabelService = getContainer().getComponentInstanceOfType(ProfileLabelService.class);
    userACL = getContainer().getComponentInstanceOfType(UserACL.class);
    relationshipManager = getContainer().getComponentInstanceOfType(RelationshipManager.class);
    spaceService = getContainer().getComponentInstanceOfType(SpaceService.class);
    settingsService = getContainer().getComponentInstanceOfType(SettingService.class);
    continuationService = mock(ContinuationService.class);
    userStateService = new UserStateService(continuationService,
                                            getContainer().getComponentInstanceOfType(CacheService.class),
                                            settingsService);
    uploadService = (MockUploadService) getContainer().getComponentInstanceOfType(UploadService.class);
    organizationService = getContainer().getComponentInstanceOfType(OrganizationService.class);
    userExportService = mock(UserExportService.class);
    accountKindService = getContainer().getComponentInstanceOfType(AccountKindService.class);
    userImportService = new UserImportService();
    userImportService.setAccountKindService(accountKindService);
    userImportService.setIdentityManager(identityManager);
    userImportService.setOrganizationService(organizationService);
    userImportService.setProfilePropertyService(profilePropertyService);
    userImportService.setLocaleConfigService(localeConfigService);
    userImportService.setPasswordRecoveryService(passwordRecoveryService);
    userImportService.setUploadService(uploadService);

    imageThumbnailService = getContainer().getComponentInstanceOfType(ImageThumbnailService.class);
    passwordRecoveryService = getContainer().getComponentInstanceOfType(PasswordRecoveryService.class);
    localeConfigService = getContainer().getComponentInstanceOfType(LocaleConfigService.class);
    settingService = getContainer().getComponentInstanceOfType(SettingService.class);
    otpService = mock(OtpService.class);
    cookieTokenService = mock(CookieTokenService.class);
    remindPasswordTokenService = mock(RemindPasswordTokenService.class);
    onboardingTokenService = mock(OnboardingTokenService.class);
    // Implemented in the web security module and registered by the
    // Kernel-Spring bridge at runtime: the endpoint resolves it from the
    // container
    sessionRevocationService = mock(SessionRevocationService.class);
    getContainer().registerComponentInstance(SessionRevocationService.class, sessionRevocationService);
    profilePropertyServiceSpy = spy(profilePropertyService);
    profileFormFieldService = spy(new ProfileFormFieldService(getContainer().getComponentInstanceOfType(ProfileSettingStorage.class),
                                                              getContainer().getComponentInstanceOfType(IdentityStorage.class),
                                                              identityManager,
                                                              getContainer().getComponentInstanceOfType(AccountKindService.class)));
    // The confirmation guard is switched off for the tests of the endpoints'
    // own behaviour; the guard tests switch it back on
    InitParams confirmationParams = new InitParams();
    ValueParam enabledParam = new ValueParam();
    enabledParam.setName(UserAccountConfirmationSettings.ENABLED_PARAM);
    enabledParam.setValue("false");
    confirmationParams.addParameter(enabledParam);
    confirmationSettings = new UserAccountConfirmationSettings(confirmationParams, organizationService, userACL);
    getContainer().registerComponentInstance(UserAccountConfirmationSettings.class, confirmationSettings);
    confirmedSessionUser = null;
    rootIdentity = createIdentity("root");
    johnIdentity = createIdentity("john");
    maryIdentity = createIdentity("mary");
    demoIdentity = createIdentity("demo");

    assertNotNull(rootIdentity);
    assertNotNull(johnIdentity);
    assertNotNull(maryIdentity);
    assertNotNull(demoIdentity);
    UserRest userRestResourcesV1 = new UserRest(userACL,
                                                organizationService,
                                                identityManager,
                                                relationshipManager,
                                                userStateService,
                                                spaceService,
                                                uploadService,
                                                userExportService,
                                                userImportService,
                                                imageThumbnailService,
                                                profilePropertyServiceSpy,
                                                passwordRecoveryService,
                                                localeConfigService,
                                                settingService,
                                                otpService,
                                                accountKindService,
                                                profileFormFieldService,
                                                cookieTokenService,
                                                remindPasswordTokenService,
                                                onboardingTokenService);
    userRest = userRestResourcesV1;
    registry(userRestResourcesV1);
  }

  public void tearDown() throws Exception {
    try {
      clearAclSessionUsers();
    } finally {
      getContainer().unregisterComponent(UserAccountConfirmationSettings.class);
      getContainer().unregisterComponent(SessionRevocationService.class);
      confirmedSessionUser = null;
      Identity mary = identityManager.getOrCreateUserIdentity("mary");
      if (mary != null && mary.getProfile().getProperty(CONTACT_LINES) != null) {
        mary.getProfile().removeProperty(CONTACT_LINES);
        identityManager.updateProfile(mary.getProfile());
      }
      super.tearDown();
      for (ProfilePropertySetting propertySetting : tearDownProfilePropertyList) {
        profilePropertyService.deleteProfilePropertySetting(propertySetting.getId());
      }
      removeResource(UserRest.class);
    }
  }

  public void testGetAllUsers() throws Exception {
    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(4, collections.getEntities().size());
  }

  public void testSearchUsers() throws Exception {

    startSessionAs("root");
    // when
    ContainerResponse response = service("GET", getURLResource("users?q=mar&isDisabled=true&limit=5&offset=0"), "", null, null);
    // then
    assertEquals(400, response.getStatus());
    Map<String, String> error = (Map<String, String>) response.getEntity();
    assertEquals("Unsupported operation: Can't search for disabled users!", error.get("error"));

    // when
    organizationService.getUserHandler().setEnabled("mary", false, false);
    response = service("GET", getURLResource("users?q=mar&isDisabled=true&limit=5&offset=0"), "", null, null);

    // then
    assertEquals(400, response.getStatus());
    error = (Map<String, String>) response.getEntity();
    assertEquals("Unsupported operation: Can't search for disabled users!", error.get("error"));

    // then
    organizationService.getUserHandler().setEnabled("mary", true, false);
    response = service("GET", getURLResource("users?q=mar&isDisabled=true&limit=5&offset=0"), "", null, null);

    // then
    assertEquals(400, response.getStatus());
    error = (Map<String, String>) response.getEntity();
    assertEquals("Unsupported operation: Can't search for disabled users!", error.get("error"));

    // test when isDisabled false
    removeResource(UserRest.class);
    identityManager = mock(IdentityManager.class);

    ListAccess<Identity> identityListAccess = new ListAccess<Identity>() {
      public Identity[] load(int index, int length) {
        List<Identity> identities = new ArrayList();
        identities.add(maryIdentity);
        Identity[] result = new Identity[identities.size()];
        return identities.toArray(result);
      }

      public int getSize() {
        return 1;
      }
    };

    when(identityManager.getIdentitiesByProfileFilter(anyString(), any(), anyBoolean())).thenReturn(identityListAccess);

    UserRest userRestResources = new UserRest(userACL,
                                              organizationService,
                                              identityManager,
                                              relationshipManager,
                                              userStateService,
                                              spaceService,
                                              uploadService,
                                              userExportService,
                                              userImportService,
                                              imageThumbnailService,
                                              profilePropertyService,
                                              passwordRecoveryService,
                                              localeConfigService,
                                              settingService,
                                              otpService,
                                              accountKindService,
                                              profileFormFieldService,
                                              cookieTokenService,
                                              remindPasswordTokenService,
                                              onboardingTokenService);
    registry(userRestResources);

    // when
    response = service("GET", getURLResource("users?q=mar&limit=5&offset=0"), "", null, null);

    // then
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    // when
    response = service("GET", getURLResource("users?q=mar&isDisabled=false&limit=5&offset=0"), "", null, null);

    // then
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
  }

  public void testGetDisabledUsers() throws Exception {
    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users?limit=5&offset=0&isDisabled=true"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertNotNull(collections);
    int initialSize = collections.getEntities().size();

    // when
    maryIdentity.setEnable(false);
    johnIdentity.setEnable(false);
    identityManager.updateIdentity(maryIdentity);
    identityManager.updateIdentity(johnIdentity);
    response = service("GET", getURLResource("users?limit=5&offset=0&isDisabled=true"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(initialSize + 2, collections.getEntities().size());

    // when
    maryIdentity.setEnable(true);
    johnIdentity.setEnable(true);
    identityManager.updateIdentity(maryIdentity);
    identityManager.updateIdentity(johnIdentity);
    response = service("GET", getURLResource("users?limit=5&offset=0&isDisabled=true"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(initialSize, collections.getEntities().size());
  }

  public void testGetUsersByUserType() throws Exception {
    startSessionAs("root");
    Profile profile = maryIdentity.getProfile();
    profile.setProperty(Profile.EXTERNAL, "true");
    identityManager.updateProfile(profile);

    // when
    ContainerResponse response = service("GET", getURLResource("users?limit=5&offset=0"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(3, collections.getEntities().size());

    // when
    response = service("GET", getURLResource("users?limit=5&offset=0&userType=internal"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(3, collections.getEntities().size());

    // when
    response = service("GET", getURLResource("users?limit=5&offset=0&userType=external"), "", null, null);
    // then
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
  }

  public void testGetAllUsersWithExtraFields() throws Exception {
    Space spaceTest = getSpaceInstance(700, "root");
    spaceTest.getId();
    addMemberRow(spaceTest, "mary");
    addMemberRow(spaceTest, "john");
    addMemberRow(spaceTest, "demo");

    relationshipManager.inviteToConnect(rootIdentity, maryIdentity);

    relationshipManager.inviteToConnect(demoIdentity, rootIdentity);

    relationshipManager.inviteToConnect(rootIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, rootIdentity);

    relationshipManager.inviteToConnect(maryIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, maryIdentity);

    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, demoIdentity);

    startSessionAs("root");
    ContainerResponse response =
                               service("GET",
                                       getURLResource("users?limit=5&offset=0&expand=all,connectionsCount,spacesCount,connectionsInCommonCount,relationshipStatus"),
                                       "",
                                       null,
                                       null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(4, collections.getEntities().size());

    List<? extends DataEntity> entities = collections.getEntities();
    for (DataEntity dataEntity : entities) {
      String username = dataEntity.get("username").toString();
      if (StringUtils.equals(username, "root")) {
        continue;
      }
      String connectionsCount = dataEntity.get("connectionsCount").toString();
      String spacesCount = dataEntity.get("spacesCount").toString();
      String connectionsInCommonCount = dataEntity.get("connectionsInCommonCount").toString();
      String relationshipStatus = dataEntity.get("relationshipStatus").toString();
      if (StringUtils.equals(username, "john")) {
        assertEquals("3", connectionsCount);
      } else {
        assertEquals("1", connectionsCount);
      }
      assertEquals("1", spacesCount);
      if (StringUtils.equals(username, "john")) {
        assertEquals("CONFIRMED", relationshipStatus);
      } else if (StringUtils.equals(username, "mary")) {
        assertEquals("OUTGOING", relationshipStatus);
      } else if (StringUtils.equals(username, "demo")) {
        assertEquals("INCOMING", relationshipStatus);
      }
      if (StringUtils.equals(username, "john")) {
        assertEquals("0", connectionsInCommonCount);
      } else {
        assertEquals("1", connectionsInCommonCount);
      }
    }
  }

  public void testGetOnlineUsers() throws Exception {
    startSessionAs("root");
    when(continuationService.getConnectedUserIds()).thenReturn(new LinkedHashSet<>(Arrays.asList("john", "mary")));

    ContainerResponse response = service("GET", getURLResource("users?status=online&limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(2, collections.getEntities().size()); // john and mary
  }

  public void testGetOnlineUsersOfSpace() throws Exception {
    startSessionAs("root");

    Space spaceTest = getSpaceInstance(0, "root");
    String spaceId = spaceTest.getId();
    addMemberRow(spaceTest, "john");

    when(continuationService.isPresent("john")).thenReturn(true);
    when(continuationService.isPresent("mary")).thenReturn(true);

    ContainerResponse response = service("GET", getURLResource("users?status=online&spaceId=" + spaceId), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size()); // only john
    // non existing space
    response = service("GET", getURLResource("users?status=online&spaceId=600"), "", null, null);
    assertNotNull(response);
    assertEquals(404, response.getStatus());
    ErrorResource errorResource = (ErrorResource) response.getEntity();
    assertEquals("space not found", errorResource.getDeveloperMessage());
    assertEquals("space 600 does not exist", errorResource.getMessage());
  }

  public void testGetUserById() throws Exception {
    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/john?expand=settings"), "", null, null);
    String etag = response.getHttpHeaders().get("etag").toString();
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    ProfileEntity userEntity = getBaseEntity(response.getEntity(), ProfileEntity.class);
    assertEquals("john", userEntity.getUsername());

    ContainerResponse response1 = service("GET", getURLResource("users/john?expand=settings"), "", null, null);
    String etag1 = response1.getHttpHeaders().get("etag").toString();
    assertEquals(etag, etag1);

    ProfileLabel label = new ProfileLabel();
    label.setLabel("labelTest");
    label.setLanguage("en");
    label.setObjectType("profileProperty");
    label.setObjectId(profilePropertyService.getProfileSettingByName(Profile.LOCATION).getId().toString());
    profileLabelService.createLabel(label);
    ContainerResponse response2 = service("GET", getURLResource("users/john?expand=settings"), "", null, null);
    String etag2 = response2.getHttpHeaders().get("etag").toString();
    assertNotEquals(etag1, etag2);

    ContainerResponse response3 = service("GET", getURLResource("users/john?expand=settings"), "", null, null);
    String etag3 = response3.getHttpHeaders().get("etag").toString();
    assertEquals(etag2, etag3);
  }

  /**
   * A hide made through the service alone, with no profile update, renews the
   * owner's cached identity, whose cache time the ETag carries: another
   * viewer's answer depends on the properties the owner hid
   */
  public void testGetUserEtagFollowsThePropertiesTheOwnerHid() throws Exception {
    long johnIdentityId = Long.parseLong(johnIdentity.getId());
    long positionSettingId = profilePropertyService.getProfileSettingByName(Profile.POSITION).getId();
    startSessionAs("mary");
    try {
      String etag = service("GET", getURLResource("users/john"), "", null, null).getHttpHeaders().get("etag").toString();
      assertEquals(etag, service("GET", getURLResource("users/john"), "", null, null).getHttpHeaders().get("etag").toString());

      profilePropertyService.hidePropertySetting(johnIdentityId, positionSettingId);
      String hiddenEtag = service("GET", getURLResource("users/john"), "", null, null).getHttpHeaders().get("etag").toString();
      assertNotEquals(etag, hiddenEtag);

      profilePropertyService.showPropertySetting(johnIdentityId, positionSettingId);
      assertNotEquals(hiddenEtag,
                      service("GET", getURLResource("users/john"), "", null, null).getHttpHeaders().get("etag").toString());
    } finally {
      profilePropertyService.showPropertySetting(johnIdentityId, positionSettingId);
    }
  }

  public void testGetUserProfilePropertiesById() throws Exception {
    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/john?expand=settings"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    DataEntity dataEntity = (DataEntity) response.getEntity();
    ArrayList collections = (ArrayList) dataEntity.get("properties");
    assertFalse(collections.isEmpty());
  }

  public void testGetUserAvatarForAnonymous() throws Exception {
    String user = "john";

    uploadUserAvatar(user);

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", avatarUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + user + "/avatar"), "", null, null);
    assertNotNull(response);
    assertEquals(404, response.getStatus());

    response = service("GET", getURLResource("users/" + LinkProvider.DEFAULT_IMAGE_REMOTE_ID + "/avatar"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
  }

  public void testGetUserAvatarForAuthentiticatedUser() throws Exception {
    String user = "john";

    uploadUserAvatar(user);

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", avatarUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + user + "/avatar"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + LinkProvider.DEFAULT_IMAGE_REMOTE_ID + "/avatar"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
  }

  public void testGetUserAvatarWithDefaultSize() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", avatarUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    BufferedImage receivedImage = ImageIO.read(new ByteArrayInputStream((byte[]) response.getEntity()));
    assertEquals(100, receivedImage.getWidth());
    assertEquals(100, receivedImage.getHeight());

  }

  public void testGetUserAvatarWithOriginalSize() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");
    avatarUrl += "&size=0x0";
    ContainerResponse response = service("GET", avatarUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    BufferedImage receivedImage = ImageIO.read(new ByteArrayInputStream((byte[]) response.getEntity()));
    assertEquals(512, receivedImage.getWidth());
    assertEquals(512, receivedImage.getHeight());

  }

  public void testGetUserAvatarAtAListedSize() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", avatarUrl + "&size=35x35", "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    BufferedImage receivedImage = ImageIO.read(new ByteArrayInputStream((byte[]) response.getEntity()));
    assertEquals(50, receivedImage.getWidth());
    assertEquals(50, receivedImage.getHeight());
  }

  public void testGetUserAvatarWithAnUnusableSize() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    for (String size : new String[] { "-100x100", "100x-100", "0x-1", "-1x0", "axb", "100x" + "9".repeat(20) }) {
      ContainerResponse response = service("GET", avatarUrl + "&size=" + size, "", null, null);
      assertNotNull(response);
      assertEquals(size, 400, response.getStatus());
    }
  }

  public void testGetUserAvatarReadsTheOriginalOnlyWhenItIsSent() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");
    long originalId = identityManager.getAvatarFileInfo(identity).getId();

    // creates the small picture, whose creation reads the original
    ContainerResponse response = service("GET", avatarUrl + "&size=35x35", "", null, null);
    assertEquals(200, response.getStatus());
    byte[] smallPicture = (byte[]) response.getEntity();

    FileService fileService = getContainer().getComponentInstanceOfType(FileService.class);
    FileService readingFileService = mock(FileService.class, delegatesTo(fileService));
    Object[] fileReaders = { getContainer().getComponentInstanceOfType(IdentityStorage.class),
        getContainer().getComponentInstanceOfType(RDBMSIdentityStorageImpl.class), imageThumbnailService };
    for (Object fileReader : fileReaders) {
      ReflectionTestUtils.setField(fileReader, "fileService", readingFileService);
    }
    try {
      // neither the profile nor the id of the avatar file are cached anymore
      SocialStorageCacheService cacheService = getContainer().getComponentInstanceOfType(SocialStorageCacheService.class);
      cacheService.getProfileCache().clearCache();
      cacheService.getProfileAvatarCache().clearCache();

      response = service("GET", avatarUrl + "&size=35x35", "", null, null);
      assertEquals(200, response.getStatus());
      assertTrue(Arrays.equals(smallPicture, (byte[]) response.getEntity()));
      verify(readingFileService, never()).getFile(originalId);

      response = service("GET", avatarUrl + "&size=0x0", "", null, null);
      assertEquals(200, response.getStatus());
      assertEquals(512, ImageIO.read(new ByteArrayInputStream((byte[]) response.getEntity())).getWidth());
      verify(readingFileService, times(1)).getFile(originalId);
    } finally {
      for (Object fileReader : fileReaders) {
        ReflectionTestUtils.setField(fileReader, "fileService", fileService);
      }
    }
  }

  public void testGetUserAvatarWithoutItsFile() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");
    long originalId = identityManager.getAvatarFileInfo(identity).getId();

    getContainer().getComponentInstanceOfType(FileService.class).deleteFile(originalId);
    restartTransaction();
    assertNull(identityManager.getAvatarFileInfo(identity));

    byte[] defaultAvatar = "default avatar".getBytes(StandardCharsets.UTF_8);
    byte[] loadedDefaultAvatar = setDefaultUserAvatar(defaultAvatar);
    try {
      ContainerResponse response = service("GET", avatarUrl + "&size=35x35", "", null, null);
      assertNotNull(response);
      assertEquals(200, response.getStatus());
      // nothing to read: the default avatar is answered
      assertTrue(Arrays.equals(defaultAvatar, ((InputStream) response.getEntity()).readAllBytes()));
    } finally {
      setDefaultUserAvatar(loadedDefaultAvatar);
    }
  }

  public void testGetUserAvatarWhoseContentIsLost() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");
    long originalId = identityManager.getAvatarFileInfo(identity).getId();
    byte[] defaultAvatar = "default avatar".getBytes(StandardCharsets.UTF_8);

    // the headers of the picture while it can be read
    Long lastUpdated = identity.getProfile().getAvatarLastUpdated();
    EntityTag pictureTag = new EntityTag(lastUpdated + "-0x0");
    Date pictureDate = new Date(lastUpdated);
    ContainerResponse picture = service("GET", avatarUrl + "&size=0x0", "", null, null);
    assertEquals(pictureTag, picture.getHttpHeaders().getFirst("ETag"));
    assertEquals(pictureDate, picture.getHttpHeaders().getFirst("Last-Modified"));
    assertNotNull(picture.getHttpHeaders().getFirst("Expires"));

    FileService fileService = getContainer().getComponentInstanceOfType(FileService.class);
    FileService losingFileService = mock(FileService.class, delegatesTo(fileService));
    Object[] fileReaders = { getContainer().getComponentInstanceOfType(IdentityStorage.class),
        getContainer().getComponentInstanceOfType(RDBMSIdentityStorageImpl.class), imageThumbnailService };
    for (Object fileReader : fileReaders) {
      ReflectionTestUtils.setField(fileReader, "fileService", losingFileService);
    }
    byte[] loadedDefaultAvatar = setDefaultUserAvatar(defaultAvatar);
    try {
      // a store which fails to read a lost content, as the database one does,
      // then one which gives the file without it, as the file system one does
      for (boolean failing : new boolean[] { true, false }) {
        if (failing) {
          doThrow(new FileStorageException("Lost content")).when(losingFileService).getFile(originalId);
        } else {
          doReturn(new FileItem(fileService.getFileInfo(originalId), null)).when(losingFileService).getFile(originalId);
        }
        SocialStorageCacheService cacheService = getContainer().getComponentInstanceOfType(SocialStorageCacheService.class);
        cacheService.getProfileCache().clearCache();
        cacheService.getProfileAvatarCache().clearCache();
        // with empty caches, then with the ones the first answer filled
        for (int i = 0; i < 2; i++) {
          ContainerResponse response = service("GET", avatarUrl + "&size=0x0", "", null, null);
          assertNotNull(response);
          assertEquals(200, response.getStatus());
          assertTrue(Arrays.equals(defaultAvatar, ((InputStream) response.getEntity()).readAllBytes()));
          // in place of the picture: not kept, and nothing of the picture's headers
          assertNotStored(response);
          assertNull(response.getHttpHeaders().getFirst("Expires"));
          assertNotEquals(pictureTag, response.getHttpHeaders().getFirst("ETag"));
          assertNotEquals(pictureDate, response.getHttpHeaders().getFirst("Last-Modified"));
        }
      }
    } finally {
      for (Object fileReader : fileReaders) {
        ReflectionTestUtils.setField(fileReader, "fileService", fileService);
      }
      setDefaultUserAvatar(loadedDefaultAvatar);
    }

    // the default picture asked for itself keeps its cache
    ContainerResponse response = service("GET",
                                         getURLResource("users/" + LinkProvider.DEFAULT_IMAGE_REMOTE_ID + "/avatar"),
                                         "",
                                         null,
                                         null);
    CacheControl cacheControl = (CacheControl) response.getHttpHeaders().getFirst("Cache-Control");
    assertEquals(259200, cacheControl.getMaxAge());
  }

  /**
   * The default picture isn't part of the test resources: the service under test
   * is given known bytes to send as its default one.
   *
   * @return the bytes the service held before
   */
  private byte[] setDefaultUserAvatar(byte[] content) {
    byte[] previous = (byte[]) ReflectionTestUtils.getField(userRest, "defaultUserAvatar");
    ReflectionTestUtils.setField(userRest, "defaultUserAvatar", content);
    return previous;
  }

  public void testGetUserAvatarWhenNoSmallPictureCanBeMade() throws Exception {
    String user = "john";

    uploadUserAvatar(user, "user.png");

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String avatarUrl = identity.getProfile().getAvatarUrl().replace("/portal/rest", "");

    ImageResizeService failingResizeService = mock(ImageResizeService.class);
    when(failingResizeService.scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean()))
                                                                                                .thenThrow(new IllegalStateException("Resize failure"));
    Object resizeService = ReflectionTestUtils.getField(imageThumbnailService, "imageResizeService");
    ReflectionTestUtils.setField(imageThumbnailService, "imageResizeService", failingResizeService);
    try {
      ContainerResponse response = service("GET", avatarUrl + "&size=192x192", "", null, null);
      assertNotNull(response);
      assertEquals(200, response.getStatus());
      assertEquals(512, ImageIO.read((InputStream) response.getEntity()).getWidth());
    } finally {
      ReflectionTestUtils.setField(imageThumbnailService, "imageResizeService", resizeService);
    }
  }

  public void testGetUserBannerForAnonymous() throws Exception {
    String user = "john";

    uploadUserBanner(user);

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String bannerUrl = identity.getProfile().getBannerUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", bannerUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + user + "/banner"), "", null, null);
    assertNotNull(response);
    assertEquals(404, response.getStatus());

    response = service("GET", getURLResource("users/" + LinkProvider.DEFAULT_IMAGE_REMOTE_ID + "/banner"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
  }

  public void testGetUserBannerForAuthentiticatedUser() throws Exception {
    String user = "john";

    uploadUserBanner(user);

    startSessionAs("mary");

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, user);
    String bannerUrl = identity.getProfile().getBannerUrl().replace("/portal/rest", "");

    ContainerResponse response = service("GET", bannerUrl, "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + user + "/banner"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    response = service("GET", getURLResource("users/" + LinkProvider.DEFAULT_IMAGE_REMOTE_ID + "/banner"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
  }

  public void testGetConnectionsOfUser() throws Exception {
    startSessionAs("root");
    relationshipManager.inviteToConnect(rootIdentity, demoIdentity);
    relationshipManager.confirm(demoIdentity, rootIdentity);

    ContainerResponse response = service("GET", getURLResource("users/root/connections?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
    ProfileEntity userEntity = getBaseEntity(collections.getEntities().get(0), ProfileEntity.class);
    assertEquals("demo", userEntity.getUsername());
  }

  public void testGetInvitationsOfUser() throws Exception {
    relationshipManager.inviteToConnect(demoIdentity, rootIdentity);

    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/connections/invitations?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
    ProfileEntity userEntity = getBaseEntity(collections.getEntities().get(0), ProfileEntity.class);
    assertEquals("demo", userEntity.getUsername());
  }

  public void testGetPendingOfUser() throws Exception {
    relationshipManager.inviteToConnect(rootIdentity, demoIdentity);

    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/connections/pending?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
    ProfileEntity userEntity = getBaseEntity(collections.getEntities().get(0), ProfileEntity.class);
    assertEquals("demo", userEntity.getUsername());
  }

  public void testGetSpacesOfUser() throws Exception {
    getSpaceInstance(0, "root");
    getSpaceInstance(1, "john");
    getSpaceInstance(2, "demo");
    getSpaceInstance(3, "demo");
    getSpaceInstance(4, "mary");

    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/root/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    startSessionAs("john");
    relationshipManager.inviteToConnect(johnIdentity, demoIdentity);
    relationshipManager.confirm(demoIdentity, johnIdentity);
    response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    startSessionAs("demo");
    response = service("GET", getURLResource("users/demo/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(2, collections.getEntities().size());

    startSessionAs("john");
    response = service("GET", getURLResource("users/demo/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    startSessionAs("john");
    response = service("GET", getURLResource("users/mary/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(403, response.getStatus());

    startSessionAs("root");
    response = service("GET", getURLResource("users/demo/spaces?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(2, collections.getEntities().size());
  }

  public void testGetSpacesOfUserHidesTheHiddenSpacesAConnectionIsNotIn() throws Exception {
    // john has a public space and a hidden one. mary and demo are both connected
    // to john; only demo is a member of the hidden space.
    getSpaceInstance(10, "john");
    Space hiddenSpace = getSpaceInstance(11, "john");
    hiddenSpace.setVisibility(Space.HIDDEN);
    spaceService.updateSpace(hiddenSpace);
    addMemberRow(hiddenSpace, "demo");

    relationshipManager.inviteToConnect(maryIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, maryIdentity);
    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, demoIdentity);

    // A connection who is not a member of the hidden space does not receive it
    // (eXIP note 50524, Security, point O1): the legacy listing applies the same
    // visibility rules as GET /social/rest/users/{username}/spaces
    startSessionAs("mary");
    ContainerResponse response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0&returnSize=true"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());
    assertEquals(1, collections.getSize());

    // A connection who is a member of the hidden space still receives it
    startSessionAs("demo");
    response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0&returnSize=true"), "", null, null);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(2, collections.getEntities().size());
    assertEquals(2, collections.getSize());

    // The owner and the super user keep the whole listing
    startSessionAs("john");
    response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0"), "", null, null);
    assertEquals(200, response.getStatus());
    assertEquals(2, ((CollectionEntity) response.getEntity()).getEntities().size());

    startSessionAs("root");
    response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0"), "", null, null);
    assertEquals(200, response.getStatus());
    assertEquals(2, ((CollectionEntity) response.getEntity()).getEntities().size());
  }

  public void testGetSpacesOfUserNarrowsAnExternalConnectionToCommonSpaces() throws Exception {
    // john has a public space shared with demo and a public space of his own.
    // mary and demo are both confirmed connections of john; demo is external.
    Space commonSpace = getSpaceInstance(12, "john");
    addMemberRow(commonSpace, "demo");
    getSpaceInstance(13, "john");

    relationshipManager.inviteToConnect(maryIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, maryIdentity);
    relationshipManager.inviteToConnect(demoIdentity, johnIdentity);
    relationshipManager.confirm(johnIdentity, demoIdentity);
    markExternal(demoIdentity, true);
    try {
      // The viewer-axis matrix applies to this endpoint too (eXIP note 50524,
      // Security): an external connection receives the spaces it has in common
      // with the owner only, whatever the relationship grants an internal one
      startSessionAs("demo");
      ContainerResponse response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0&returnSize=true"), "", null, null);
      assertEquals(200, response.getStatus());
      CollectionEntity collections = (CollectionEntity) response.getEntity();
      assertEquals(1, collections.getEntities().size());
      assertEquals(1, collections.getSize());

      // The same relationship, held by an internal connection, gets the whole
      // visible listing — the external flag is the only discriminator here
      startSessionAs("mary");
      response = service("GET", getURLResource("users/john/spaces?limit=5&offset=0&returnSize=true"), "", null, null);
      assertEquals(200, response.getStatus());
      collections = (CollectionEntity) response.getEntity();
      assertEquals(2, collections.getEntities().size());
      assertEquals(2, collections.getSize());
    } finally {
      // The profile property outlives this test in the shared test database
      markExternal(demoIdentity, false);
    }
  }

  /**
   * No user, an administrator included, may write the account kind through
   * the single-property PATCH nor through the profile properties PATCH.
   */
  public void testUpdateProfileAccountKindIsRefused() throws Exception {
    startSessionAs("root", true);
    ContainerResponse response = patchProfileAttribute("root", Profile.ACCOUNT_KIND, "bot");
    assertEquals(401, response.getStatus());
    assertNull(identityManager.getOrCreateUserIdentity("root").getProfile().getProperty(Profile.ACCOUNT_KIND));

    ProfilePropertySettingEntity kindProperty = new ProfilePropertySettingEntity();
    kindProperty.setPropertyName(Profile.ACCOUNT_KIND);
    kindProperty.setValue("bot");
    response = getResponse("PATCH",
                           "/v1/social/users/root/profile/properties",
                           new JSONArray(Collections.singletonList(kindProperty)).toString());
    assertEquals(401, response.getStatus());
    assertNull(identityManager.getOrCreateUserIdentity("root").getProfile().getProperty(Profile.ACCOUNT_KIND));
  }

  /**
   * The default banner value resets the banner only: sent with the account
   * kind's name, it is a write of the account kind, refused, and the stored
   * kind is kept.
   */
  public void testRemoveAccountKindWithTheDefaultBannerValueIsRefused() throws Exception {
    Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    try {
      profile.setProperty(Profile.ACCOUNT_KIND, TestAccountKindPlugin.KIND);
      identityManager.updateProfile(profile);

      startSessionAs("mary");
      ContainerResponse response = patchProfileAttribute("mary", Profile.ACCOUNT_KIND, "DEFAULT_BANNER");
      assertEquals(401, response.getStatus());
      assertEquals(TestAccountKindPlugin.KIND,
                   identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.ACCOUNT_KIND));
    } finally {
      profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.ACCOUNT_KIND);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * An account of a kind keeping its manager for administrators cannot remove
   * its own manager with the default banner value, and can still reset its
   * banner with it.
   */
  public void testRemoveManagerOfAccountOfKindWithTheDefaultBannerValueIsRefused() throws Exception {
    setKindMembership("mary", true);
    Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    try {
      profile.setProperty(Profile.MANAGER, "root");
      identityManager.updateProfile(profile);

      startSessionAs("mary");
      ContainerResponse response = patchProfileAttribute("mary", Profile.MANAGER, "DEFAULT_BANNER");
      assertEquals(401, response.getStatus());
      assertEquals("root", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER));

      response = patchProfileAttribute("mary", Profile.BANNER, "DEFAULT_BANNER");
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
      assertEquals("root", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER));
    } finally {
      setKindMembership("mary", false);
      profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.MANAGER);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * An account of a kind keeping its manager for administrators cannot change
   * its own manager; an administrator can.
   */
  public void testUpdateManagerOfAccountOfKind() throws Exception {
    setKindMembership("mary", true);
    try {
      startSessionAs("mary");
      ContainerResponse response = patchProfileAttribute("mary", Profile.MANAGER, "demo");
      assertEquals(401, response.getStatus());
      assertNotEquals("demo", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER));

      startSessionAs("root", true);
      response = patchProfileAttribute("mary", Profile.MANAGER, "root");
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
      assertEquals("root", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER));
    } finally {
      setKindMembership("mary", false);
      Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.MANAGER);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * Such an account cannot change its own manager through the profile
   * properties PATCH either, where the multi-valued manager comes as children.
   */
  public void testUpdateManagerOfAccountOfKindThroughTheProfileProperties() throws Exception {
    setKindMembership("mary", true);
    try {
      startSessionAs("mary");
      JSONObject manager = new JSONObject();
      manager.put("propertyName", Profile.MANAGER);
      manager.put("multiValued", true);
      manager.put("children", new JSONArray(Collections.singletonList(new JSONObject().put("value", "demo"))));
      ContainerResponse response = getResponse("PATCH",
                                               "/v1/social/users/mary/profile/properties",
                                               new JSONArray(Collections.singletonList(manager)).toString());
      assertEquals(401, response.getStatus());
      assertFalse(String.valueOf(identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER))
                        .contains("demo"));
    } finally {
      setKindMembership("mary", false);
      Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.MANAGER);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * No user, an administrator included, may write the account kind through
   * the profile entity PATCH, which reads it through its {@code accountKind}
   * setter.
   */
  public void testUpdateAccountKindThroughTheProfileEntityIsRefused() throws Exception {
    startSessionAs("root", true);
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.ACCOUNT_KIND, TestAccountKindPlugin.KIND);
    ContainerResponse response = getResponse("PATCH", "/v1/social/users/root/profile", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 401, response.getStatus());
    assertNull(identityManager.getOrCreateUserIdentity("root").getProfile().getProperty(Profile.ACCOUNT_KIND));
  }

  /**
   * A user who is not an account of the kind changes its own manager, as
   * before.
   */
  public void testUpdateManagerOfAccountNotOfKind() throws Exception {
    setKindMembership("mary", false);
    try {
      startSessionAs("mary");
      ContainerResponse response = patchProfileAttribute("mary", Profile.MANAGER, "demo");
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
      assertEquals("demo", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.MANAGER));
    } finally {
      Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.MANAGER);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * The user entity carries the account kind of an account of a declared
   * kind, and no {@code accountKind} field for a kind no plugin declares or
   * for no kind.
   */
  public void testGetUserExposesADeclaredAccountKind() throws Exception {
    startSessionAs("root");
    Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    try {
      profile.setProperty(Profile.ACCOUNT_KIND, TestAccountKindPlugin.KIND);
      identityManager.updateProfile(profile);
      assertEquals(TestAccountKindPlugin.KIND, getUserEntity("mary").getDataEntity().get(ProfileEntity.ACCOUNT_KIND));

      profile.setProperty(Profile.ACCOUNT_KIND, "undeclared");
      identityManager.updateProfile(profile);
      assertFalse(getUserEntity("mary").getDataEntity().containsKey(ProfileEntity.ACCOUNT_KIND));

      profile.removeProperty(Profile.ACCOUNT_KIND);
      identityManager.updateProfile(profile);
      assertFalse(getUserEntity("mary").getDataEntity().containsKey(ProfileEntity.ACCOUNT_KIND));
    } finally {
      profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      profile.removeProperty(Profile.ACCOUNT_KIND);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * Reads the user entity of a user.
   *
   * @param userName the user
   * @return the user entity
   */
  private ProfileEntity getUserEntity(String userName) throws Exception {
    ContainerResponse response = service("GET", getURLResource("users/" + userName), "", null, null);
    assertEquals(200, response.getStatus());
    return getBaseEntity(response.getEntity(), ProfileEntity.class);
  }

  /**
   * Sends the single-property PATCH of a user profile.
   *
   * @param userName the user whose profile is updated
   * @param name the property name
   * @param value the property value
   * @return the response
   */
  private ContainerResponse patchProfileAttribute(String userName, String name, String value) throws Exception {
    byte[] formData = ("name=" + name + "&value=" + value).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    return service("PATCH", getURLResource("users/" + userName), "", headers, formData);
  }

  /**
   * Registers the test account kind and makes the user a member of its group,
   * or removes every membership the user holds in it.
   *
   * @param userName the user
   * @param member whether the user must be a member of the kind's group
   */
  private void setKindMembership(String userName, boolean member) throws Exception {
    TestAccountKindPlugin.removeMemberships(organizationService, userName);
    if (member) {
      TestAccountKindPlugin.linkMembership(organizationService, userName, "member");
    }
  }

  private void markExternal(Identity identity, boolean external) {
    Profile profile = identityManager.getOrCreateUserIdentity(identity.getRemoteId()).getProfile();
    profile.setProperty(Profile.EXTERNAL, String.valueOf(external));
    identityManager.updateProfile(profile);
  }

  public void testGetCommonSpaces() throws Exception {
    Space spaceTest = getSpaceInstance(0, "root");
    Space spaceTest1 = getSpaceInstance(1, "demo");

    startSessionAs("root");
    ContainerResponse response = service("GET", getURLResource("users/root/spaces/john?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collections = (CollectionEntity) response.getEntity();
    assertEquals(0, collections.getEntities().size());

    addMemberRow(spaceTest, "john");
    response = service("GET", getURLResource("users/root/spaces/john?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    // A space where john is only invited is not a common space
    Space spaceInvited = getSpaceInstance(2, "root");
    addRow(spaceInvited, "john", SpaceMembershipStatus.INVITED);
    response = service("GET", getURLResource("users/root/spaces/john?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    startSessionAs("john");
    response = service("GET", getURLResource("users/john/spaces/root?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(1, collections.getEntities().size());

    addMemberRow(spaceTest1, "john");
    addMemberRow(spaceTest1, "root");

    response = service("GET", getURLResource("users/john/spaces/root?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    collections = (CollectionEntity) response.getEntity();
    assertEquals(2, collections.getEntities().size());

    startSessionAs("demo");
    response = service("GET", getURLResource("users/john/spaces/root?limit=5&offset=0"), "", null, null);
    assertNotNull(response);
    assertEquals(403, response.getStatus());
  }

  public void testUpdateProfileAttribute() throws Exception {
    startSessionAs("root");
    String propertyName = "firstName";
    String propertyValue = "Root";
    byte[] formData = ("name=" + propertyName + "&value=" + propertyValue).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    Identity identity = identityManager.getOrCreateUserIdentity("root");
    assertNotNull(identity);
    assertEquals(propertyValue, identity.getProfile().getProperty(propertyName));
    response = service("PATCH", getURLResource("users/john"), "", headers, formData);
    assertNotNull(response);
    assertEquals("User root shouldn't be able to modify john attributes", 401, response.getStatus());
  }

  public void testUpdateEmailNoOTPCode() throws Exception {
    startSessionAs("root");
    String email = "root@test.com";
    byte[] formData = ("name=email&value=" + email).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 400, response.getStatus());
  }

  public void testUpdateEmailWithWrongOTPCode() throws Exception {
    startSessionAs("root");
    doThrow(IllegalAccessException.class).when(otpService)
                                         .validateOtp(any(), any(), any());
    String email = "root@test.com";
    byte[] formData = ("name=email&value=" + email + "&otpMethod=test&otpCode=123&currentOtpCode=777").getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 400, response.getStatus());
  }

  public void testUpdateEmailWithCorrectOTPCode() throws Exception {
    startSessionAs("root");
    doNothing().when(otpService).validateOtp("root", "test", "1234");
    String email = "root@test.com";
    byte[] formData = ("name=email&value=" + email + "&otpMethod=test&otpCode=1234&currentOtpCode=777").getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
  }

  public void testUpdateProfileAvatar() throws Exception {
    startSessionAs("root");

    String uploadId = "testtest";
    byte[] formData = ("name=avatar&value=" + uploadId).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 500, response.getStatus());

    URL resource = getClass().getClassLoader().getResource("blank.gif");
    uploadService.createUploadResource(uploadId, resource.getFile(), "avatar.png", "image/png");
    response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    assertNotNull(identity);
    assertNotNull(identity.getProfile().getAvatarLastUpdated());

    InputStream avatarInputStream = identityManager.getAvatarInputStream(identity);
    String storedContent = IOUtil.getStreamContentAsString(avatarInputStream);
    String content = IOUtil.getStreamContentAsString(getClass().getClassLoader().getResourceAsStream("blank.gif"));
    assertEquals(content, storedContent);
  }

  public void testUpdateProfileBanner() throws Exception {
    startSessionAs("root");

    String uploadId = "testtest";
    byte[] formData = ("name=banner&value=" + uploadId).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 500, response.getStatus());

    URL resource = getClass().getClassLoader().getResource("blank.gif");
    uploadService.createUploadResource(uploadId, resource.getFile(), "banner.png", "image/png");
    response = service("PATCH", getURLResource("users/root/"), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    assertNotNull(identity);
    assertNotNull(identity.getProfile().getBannerLastUpdated());

    InputStream bannerInputStream = identityManager.getBannerInputStream(identity);
    String storedContent = IOUtil.getStreamContentAsString(bannerInputStream);
    String content = IOUtil.getStreamContentAsString(getClass().getClassLoader().getResourceAsStream("blank.gif"));
    assertEquals(content, storedContent);

    // Test remove banner
    byte[] formDataDefaultBanner = ("name=banner&value=DEFAULT_BANNER").getBytes();
    ContainerResponse responseDefaultBanner = service("PATCH", getURLResource("users/root/"), "", headers, formDataDefaultBanner);
    identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    // assertEquals("DEFAULT_BANNER", identity.getProfile().getBannerUrl());
    assertNull(identity.getProfile().getProperty("banner"));
    assertNotNull(responseDefaultBanner);
    assertEquals(String.valueOf(responseDefaultBanner.getEntity()), 204, responseDefaultBanner.getStatus());
  }

  public void testImportUsersWithCustomProperties() throws Exception {
    startSessionAs("root");

    //
    ProfilePropertySetting profilePropertySetting = new ProfilePropertySetting();
    profilePropertySetting.setPropertyName("custom-multi-property");
    profilePropertySetting.setMultiValued(true);
    profilePropertySetting = profilePropertyService.createPropertySetting(profilePropertySetting);
    tearDownProfilePropertyList.add(profilePropertySetting);

    ProfilePropertySetting profilePropertySetting1 = new ProfilePropertySetting();
    profilePropertySetting1.setPropertyName("first-property");
    profilePropertySetting1.setMultiValued(false);
    profilePropertySetting1.setEditable(true);
    profilePropertySetting1.setParentId(profilePropertySetting.getId());
    profilePropertySetting1 = profilePropertyService.createPropertySetting(profilePropertySetting1);
    tearDownProfilePropertyList.add(profilePropertySetting1);

    ProfilePropertySetting customSinglePropertySetting = new ProfilePropertySetting();
    customSinglePropertySetting.setPropertyName("custom-single-property");
    customSinglePropertySetting.setMultiValued(false);
    customSinglePropertySetting.setEditable(true);
    customSinglePropertySetting = profilePropertyService.createPropertySetting(customSinglePropertySetting);
    tearDownProfilePropertyList.add(customSinglePropertySetting);

    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");

    String uploadId = "users-with-profile-settings.csv";
    URL resource = getClass().getClassLoader().getResource("users-with-profile-settings.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-with-profile-settings.csv", "text/csv");
    ContainerResponse response = service("POST",
                                         getURLResource("users/csv"),
                                         "",
                                         headers,
                                         ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());
    Identity importedUser = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "jack.nipper");
    Profile importedUserProfile = importedUser.getProfile();

    List<Map<String, String>> urls = (List<Map<String, String>>) importedUserProfile.getProperty(Profile.CONTACT_URLS);
    assertEquals(1, urls.size());
    assertEquals(" https://www.exoplatform.com", urls.get(0).get("value"));

    assertEquals("test", importedUserProfile.getProperty("custom-single-property"));

    // should not import multivalued properties
    List<Map<String, String>> customMultiValuedProperty =
                                                        (ArrayList<Map<String, String>>) importedUserProfile.getProperty("custom-multi-property");
    assertNull(customMultiValuedProperty);

  }

  public void testAddUserStampsApiCreationSource() throws Exception {
    startSessionAs("root");

    byte[] jsonData = ("{\"username\":\"api.created\",\"password\":\"Passw0rd!\",\"email\":\"api.created@exoplatform.com\","
        + "\"firstname\":\"Api\",\"lastname\":\"Created\"}").getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("content-type", "application/json");
    headers.putSingle("content-length", "" + jsonData.length);

    ContainerResponse response = service("POST", getURLResource("users"), "", headers, jsonData);

    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    try {
      User createdUser = organizationService.getUserHandler().findUserByName("api.created");
      assertNotNull(createdUser);
      // accounts provisioned through the API are excluded from the self
      // service account deactivation, which keys on this source
      assertEquals(UserRest.CREATION_SOURCE_API, createdUser.getCreationSource());
    } finally {
      organizationService.getUserHandler().removeUser("api.created", false);
    }
  }

  public void testDeleteUserNotifiesUserDeletionListeners() throws Exception {
    startSessionAs("root", true);
    UserHandler userHandler = organizationService.getUserHandler();
    User user = userHandler.createUserInstance("deleted.listener");
    user.setPassword("Passw0rd!");
    user.setEmail("deleted.listener@exoplatform.com");
    user.setFirstName("Deleted");
    user.setLastName("Listener");
    userHandler.createUser(user, true);
    Identity deletedIdentity = identityManager.getOrCreateUserIdentity("deleted.listener");

    List<String> createdProfiles = new ArrayList<>();
    ProfileListener profileListener = new ProfileListener() {
      @Override
      public void createProfile(ProfileLifeCycleEvent event) {
        createdProfiles.add(event.getProfile().getIdentity().getRemoteId());
      }
    };
    identityManager.registerProfileListener(profileListener);
    List<String> preDeleted = new ArrayList<>();
    List<String> postDeleted = new ArrayList<>();
    UserEventListener listener = new UserEventListener() {
      @Override
      public void preDelete(User deletedUser) {
        preDeleted.add(deletedUser.getUserName());
        // some deletion listeners resolve the identity by username
        identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, deletedUser.getUserName());
      }

      @Override
      public void postDelete(User deletedUser) {
        postDeleted.add(deletedUser.getUserName());
      }
    };
    userHandler.addUserEventListener(listener);
    try {
      ContainerResponse response = service("DELETE", getURLResource("users/deleted.listener"), "", null, null, "root");
      assertNotNull(response);
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertNull(userHandler.findUserByName("deleted.listener", UserStatus.ANY));
      assertEquals(List.of("deleted.listener"), preDeleted);
      assertEquals(List.of("deleted.listener"), postDeleted);
      assertTrue(createdProfiles.isEmpty());
      assertTrue(identityManager.getIdentity(deletedIdentity.getId()).isDeleted());
    } finally {
      identityManager.unregisterProfileListener(profileListener);
      userHandler.removeUserEventListener(listener);
      userHandler.removeUser("deleted.listener", false);
    }
  }

  public void testImportUsers() throws Exception {
    startSessionAs("root");

    String uploadId = "users-empty.csv";
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("POST",
                                         getURLResource("users/csv"),
                                         "",
                                         headers,
                                         ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);

    assertEquals(400, response.getStatus());

    URL resource = getClass().getClassLoader().getResource("users-empty.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-empty.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertEquals(400, response.getStatus());

    uploadId = "users.csv";
    resource = getClass().getClassLoader().getResource("users.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());

    uploadId = "users-update.csv";
    resource = getClass().getClassLoader().getResource("users-update.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-update.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());

    uploadId = "users-enabled.csv";
    resource = getClass().getClassLoader().getResource(uploadId);
    uploadService.createUploadResource(uploadId, resource.getFile(), uploadId, "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());

    uploadId = "users.csv";
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&progress=true").getBytes());
    assertNotNull(response);
    assertNotNull(response.getEntity());
    assertEquals(200, response.getStatus());
    assertEquals(response.getEntity().getClass(), UserImportResult.class);
    UserImportResult importResultEntity = (UserImportResult) response.getEntity();
    assertEquals(4, importResultEntity.getCount());
    assertEquals(importResultEntity.getCount(), importResultEntity.getProcessedCount());
    UploadResource uploadResource = uploadService.getUploadResource(uploadId);

    BufferedReader reader = new BufferedReader(new FileReader(uploadResource.getStoreLocation()));
    reader.readLine();
    String User = reader.readLine();
    List<String> userNames = new ArrayList<>();
    List<String> passWords = new ArrayList<>();

    while (User != null) {
      List<String> userProperties = Arrays.asList(User.split(","));
      userNames.add(userProperties.get(0));
      passWords.add(userProperties.get(3));
      User = reader.readLine();
    }

    assertNull(importResultEntity.getErrorMessages());
    assertNull(importResultEntity.getWarnMessages());

    uploadId = "users-update.csv";
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&progress=true").getBytes());
    assertNotNull(response);
    assertNotNull(response.getEntity());
    assertEquals(200, response.getStatus());
    assertEquals(response.getEntity().getClass(), UserImportResult.class);
    importResultEntity = (UserImportResult) response.getEntity();
    assertEquals(4, importResultEntity.getCount());
    assertEquals(importResultEntity.getCount(), importResultEntity.getProcessedCount());

    assertNull(importResultEntity.getErrorMessages());
    assertNull(importResultEntity.getWarnMessages());

    for (int i = 0; i < (userNames.size()); i++) {
      String userEnabled = organizationService.getUserHandler().findUserByName(userNames.get(i), UserStatus.ANY).getUserName();
      boolean result = organizationService.getUserHandler().authenticate(userEnabled, passWords.get(i));
      assertTrue(result);
    }

    // Test import enabled or disabled users
    uploadId = "users-enabled.csv";
    resource = getClass().getClassLoader().getResource(uploadId);
    uploadService.createUploadResource(uploadId, resource.getFile(), uploadId, "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&progress=true").getBytes());
    assertNotNull(response);
    assertNotNull(response.getEntity());
    assertEquals(200, response.getStatus());
    assertEquals(response.getEntity().getClass(), UserImportResult.class);
    importResultEntity = (UserImportResult) response.getEntity();
    assertEquals(2, importResultEntity.getCount());
    assertEquals(importResultEntity.getCount(), importResultEntity.getProcessedCount());

    assertNull(importResultEntity.getErrorMessages());
    assertNull(importResultEntity.getWarnMessages());
    String userEnabled = organizationService.getUserHandler().findUserByName("usera", UserStatus.ANY).getUserName();
    boolean result = organizationService.getUserHandler().authenticate(userEnabled, "successuser11");
    assertTrue(result);
    String userDisabled = organizationService.getUserHandler().findUserByName("userb", UserStatus.DISABLED).getUserName();
    try {
      organizationService.getUserHandler().authenticate(userDisabled, "successuser22");
      fail("disabled user");
    } catch (Exception e1) {
      // Expected
    }

    uploadId = "users-update-status.csv";
    resource = getClass().getClassLoader().getResource("users-update-status.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-update-status.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());

    // Test update status
    uploadId = "users-update-status.csv";
    resource = getClass().getClassLoader().getResource("users-update-status.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-update-status.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&progress=true").getBytes());
    assertNotNull(response);
    assertNotNull(response.getEntity());
    assertEquals(200, response.getStatus());
    assertEquals(response.getEntity().getClass(), UserImportResult.class);
    importResultEntity = (UserImportResult) response.getEntity();
    assertEquals(2, importResultEntity.getCount());
    assertEquals(importResultEntity.getCount(), importResultEntity.getProcessedCount());

    assertNull(importResultEntity.getErrorMessages());
    assertNull(importResultEntity.getWarnMessages());
    // Status after update
    boolean userStatusUpdated1 = organizationService.getUserHandler().findUserByName("usera", UserStatus.DISABLED).isEnabled();
    boolean userStatusUpdated2 = organizationService.getUserHandler().findUserByName("userb", UserStatus.ENABLED).isEnabled();
    assertFalse(userStatusUpdated1);
    assertTrue(userStatusUpdated2);
    organizationService.getUserHandler().setEnabled("usera", true, true);

    uploadId = "users.csv";
    uploadResource = uploadService.getUploadResource(uploadId);
    assertNotNull(uploadResource);
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&clean=true").getBytes());
    assertNotNull(response);
    assertEquals(204, response.getStatus());
    uploadResource = uploadService.getUploadResource(uploadId);
    assertNull(uploadResource);

    uploadId = "users-errors.csv";
    resource = getClass().getClassLoader().getResource("users-errors.csv");
    uploadService.createUploadResource(uploadId, resource.getFile(), "users-errors.csv", "text/csv");
    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&sync=true").getBytes());
    assertNotNull(response);
    assertNull(response.getEntity());
    assertEquals(204, response.getStatus());

    response = service("POST", getURLResource("users/csv"), "", headers, ("uploadId=" + uploadId + "&progress=true").getBytes());
    assertNotNull(response);
    assertNotNull(response.getEntity());
    assertEquals(200, response.getStatus());
    assertEquals(response.getEntity().getClass(), UserImportResult.class);
    importResultEntity = (UserImportResult) response.getEntity();
    assertEquals(6, importResultEntity.getCount());
    assertEquals(importResultEntity.getCount(), importResultEntity.getProcessedCount());
    assertNotNull(importResultEntity.getErrorMessages());
    assertEquals(2, importResultEntity.getErrorMessages().size());
    assertNotNull(importResultEntity.getWarnMessages());
    assertEquals(1, importResultEntity.getWarnMessages().size());
  }

  public void testUpdateProfileAttributes() throws Exception {
    String firstName = "Johnny";
    String lastName = "Bravo";
    String fullName = "Johnny Bravo";
    String aboutMe = "AboutMe";
    String imType = "Skype";
    String imId = "johnnyB";
    String phoneType = "work";
    String phoneNumber = "123456";
    String url = "fakeURL";

    StringBuilder input = new StringBuilder("{");
    input.append("\"");
    input.append(ProfileEntity.FIRSTNAME);
    input.append("\":\"");
    input.append(firstName);
    input.append("\",");

    input.append("\"");
    input.append(ProfileEntity.LASTNAME);
    input.append("\":\"");
    input.append(lastName);
    input.append("\",");

    input.append("\"");
    input.append(ProfileEntity.EMAIL);
    input.append("\":\"");
    input.append(johnIdentity.getProfile().getEmail());
    input.append("\",");

    input.append("\"");
    input.append(ProfileEntity.ABOUT_ME);
    input.append("\":\"");
    input.append(aboutMe);
    input.append("\",");

    input.append("\"");
    input.append(ProfileEntity.URLS);
    input.append("\":[{\"url\":\"");
    input.append(url);
    input.append("\"}]");
    input.append("}");

    startSessionAs("john");
    ContainerResponse response = getResponse("PATCH", getURLResource("users/john/profile"), input.toString());
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    assertNotNull(identity);
    assertEquals(firstName, identity.getProfile().getProperty(Profile.FIRST_NAME));
    assertEquals(lastName, identity.getProfile().getProperty(Profile.LAST_NAME));
    assertEquals(fullName, identity.getProfile().getProperty(Profile.FULL_NAME));

    List<Map<String, String>> urls = (List<Map<String, String>>) identity.getProfile().getProperty(Profile.CONTACT_URLS);
    assertNotNull(urls);
    assertEquals(1, urls.size());
    assertEquals(url, urls.get(0).get(url));
  }

  public void testUpdateUserFieldsWithValidators() throws Exception {
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");

    String user = "demo";
    startSessionAs(user);
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         headers,
                                         ("name=" + ProfileEntity.FIRSTNAME + "&value=t").getBytes());
    assertNotNull(response);
    assertEquals("demo shouldn't be allowed to update john fields. Response content: " + response.getEntity(),
                 401,
                 response.getStatus());

    response = service("PATCH",
                       getURLResource("users/" + user),
                       "",
                       headers,
                       ("name=" + ProfileEntity.FIRSTNAME + "&value=D").getBytes());
    assertNotNull(response);
    assertEquals("FIRST name format validation should return HTTP 400 code. Response content: " + response.getEntity(),
                 400,
                 response.getStatus());

    response = service("PATCH",
                       getURLResource("users/" + user),
                       "",
                       headers,
                       ("name=" + ProfileEntity.LASTNAME + "&value=T").getBytes());
    assertNotNull(response);
    assertEquals("LAST name format validation should return HTTP 400 code. Response content: " + response.getEntity(),
                 400,
                 response.getStatus());
  }

  public void testUpdateUserFieldWithValidators() throws Exception {
    String johnEmail = "john@platform.com";
    startSessionAs("john");
    JSONObject johnData = new JSONObject();
    johnData.put(ProfileEntity.EMAIL, johnEmail);
    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/john/profile?otpMethod=test&otpCode=123&currentOtpCode=777",
                                             johnData.toString());
    assertNotNull(response);
    assertEquals(204, response.getStatus());

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.USERNAME, "demo");
    data.put(ProfileEntity.FIRSTNAME, "Demo");
    data.put(ProfileEntity.LASTNAME, "Test");
    data.put(ProfileEntity.EMAIL, "demo@test.com");

    String user = "demo";
    startSessionAs(user);
    response = getResponse("PATCH", "/v1/social/users/john/profile", data.toString());
    assertNotNull(response);
    assertEquals("demo shouldn't be allowed to update john fields. Response content: " + response.getEntity(),
                 401,
                 response.getStatus());
    data.put(ProfileEntity.USERNAME, user);

    data.put(ProfileEntity.EMAIL, "WRONG_FORMAT");
    response = getResponse("PATCH", "/v1/social/users/" + user + "/profile?otpMethod=test&otpCode=123&currentOtpCode=777", data.toString());
    assertNotNull(response);
    assertEquals("Email format validation should return HTTP 400 code. Response content: " + response.getEntity(),
                 400,
                 response.getStatus());

    startSessionAs(user);
    data.put(ProfileEntity.EMAIL, johnEmail);
    response = getResponse("PATCH", "/v1/social/users/" + user + "/profile?otpMethod=test&otpCode=123&currentOtpCode=777", data.toString());
    assertNotNull(response);
    assertEquals("Email already exists return HTTP 401 code. Response content: " + response.getEntity(),
                 401,
                 response.getStatus());

    data.remove(ProfileEntity.EMAIL);
    data.put(ProfileEntity.FIRSTNAME, "d");
    response = getResponse("PATCH", "/v1/social/users/" + user + "/profile", data.toString());
    assertNotNull(response);
    assertEquals("FIRST name format validation should return HTTP 400 code. Response content: " + response.getEntity(),
                 400,
                 response.getStatus());
    data.put(ProfileEntity.FIRSTNAME, "Demo");

    data.put(ProfileEntity.LASTNAME, "t");
    response = getResponse("PATCH", "/v1/social/users/" + user + "/profile", data.toString());
    assertNotNull(response);
    assertEquals("LAST name format validation should return HTTP 400 code. Response content: " + response.getEntity(),
                 400,
                 response.getStatus());
  }

  public void testUpdateUserNewMultiProperties() throws Exception {
    startSessionAs("root");
    ProfilePropertySettingEntity profilePropertySettingEntity = new ProfilePropertySettingEntity();
    profilePropertySettingEntity.setPropertyName("new ArrayField");
    profilePropertySettingEntity.setMultiValued(false);
    ProfilePropertySettingEntity profilePropertySettingEntityChild = new ProfilePropertySettingEntity();
    profilePropertySettingEntityChild.setPropertyName("subField");
    profilePropertySettingEntityChild.setValue("subfield value");
    profilePropertySettingEntity.setChildren(Collections.singletonList(profilePropertySettingEntityChild));
    ArrayList<ProfilePropertySettingEntity> profilePropertySettingEntityList = new ArrayList<>();
    profilePropertySettingEntityList.add(profilePropertySettingEntity);
    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/root/profile/properties",
                                             new JSONArray(profilePropertySettingEntityList).toString());
    assertNotNull(response);
    assertEquals(200, response.getStatus());
  }

  public void testUpdateUserPropertiesWithEmailAsAdmin() throws Exception {
    startSessionAs("root", true);
    ProfilePropertySetting emailSetting = profilePropertyService.getProfileSettingByName("email");
    ProfilePropertySettingEntity profilePropertySettingEntity = new ProfilePropertySettingEntity();
    profilePropertySettingEntity.setPropertyName("email");
    profilePropertySettingEntity.setValue("johnsmith@acme.com");
    profilePropertySettingEntity.setId(emailSetting.getId());
    ArrayList<ProfilePropertySettingEntity> profilePropertySettingEntityList = new ArrayList<>();
    profilePropertySettingEntityList.add(profilePropertySettingEntity);
    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/john/profile/properties",
                                             new JSONArray(profilePropertySettingEntityList).toString());
    assertNotNull(response);
    assertEquals(400, response.getStatus());
  }

  public void testUpdateUserPropertiesAsAdmin() throws Exception {
    startSessionAs("root", true);
    ArrayList<ProfilePropertySettingEntity> profilePropertySettingEntityList = new ArrayList<>();

    ProfilePropertySetting firstNameSetting = profilePropertyService.getProfileSettingByName("firstName");
    ProfilePropertySettingEntity profilePropertySettingEntity = new ProfilePropertySettingEntity();
    profilePropertySettingEntity.setPropertyName("firstName");
    profilePropertySettingEntity.setValue("JOHN");
    profilePropertySettingEntity.setId(firstNameSetting.getId());
    profilePropertySettingEntityList.add(profilePropertySettingEntity);

    ProfilePropertySetting emailSetting = profilePropertyService.getProfileSettingByName("email");
    ProfilePropertySettingEntity emailPropertySettingEntity = new ProfilePropertySettingEntity();
    emailPropertySettingEntity.setPropertyName("email");
    emailPropertySettingEntity.setValue(johnIdentity.getProfile().getEmail());
    emailPropertySettingEntity.setToHide(true);
    emailPropertySettingEntity.setId(emailSetting.getId());
    profilePropertySettingEntityList.add(emailPropertySettingEntity);

    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/john/profile/properties",
                                             new JSONArray(profilePropertySettingEntityList).toString());
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    Identity identity = identityManager.getOrCreateUserIdentity("john");
    assertEquals(identity.getProfile().getProperty("firstName"), "JOHN");
    List<Long> hiddenProfilePropertyIds =
                                        profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(johnIdentity.getId()));
    assertNotNull(hiddenProfilePropertyIds);
    assertTrue(hiddenProfilePropertyIds.contains(emailSetting.getId()));
    profilePropertyService.showPropertySetting(Long.parseLong(johnIdentity.getId()), emailSetting.getId());
  }

  public void testHideUserPropertiesAsAdmin() throws Exception {
    startSessionAs("root", true);
    String propertyName = "firstName";
    String propertyValue = "John";
    ProfilePropertySetting setting = profilePropertyService.getProfileSettingByName(propertyName);
    ProfilePropertySettingEntity profilePropertySettingEntity = new ProfilePropertySettingEntity();
    profilePropertySettingEntity.setPropertyName(propertyName);
    profilePropertySettingEntity.setValue(propertyValue);
    profilePropertySettingEntity.setId(setting.getId());
    profilePropertySettingEntity.setToHide(true);
    ArrayList<ProfilePropertySettingEntity> profilePropertySettingEntityList = new ArrayList<>();
    profilePropertySettingEntityList.add(profilePropertySettingEntity);
    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/john/profile/properties",
                                             new JSONArray(profilePropertySettingEntityList).toString());
    assertNotNull(response);
    assertEquals(200, response.getStatus());

    Identity identity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    List<Long> hiddenPropertiesId = profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(identity.getId()));
    assertTrue(hiddenPropertiesId.contains(setting.getId()));
  }

  /**
   * Makes the user a member of an existing space through its member row, as
   * the member writers do. The fixture's spaces keep the group id set before
   * their creation, which createSpace does not create, so adding the user to
   * the space's group, as SpaceService#addMember does, would fail
   */
  private void addMemberRow(Space space, String username) {
    addRow(space, username, SpaceMembershipStatus.MEMBER);
  }

  private void addRow(Space space, String username, SpaceMembershipStatus status) {
    try {
      getContainer().getComponentInstanceOfType(SpaceStorage.class)
                    .changeMembership(space.getSpaceId(), username, MembershipChange.of(Set.of(status), Set.of()));
    } catch (ObjectNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }

  private Space getSpaceInstance(int number, String creator) throws Exception {
    Space space = new Space();
    space.setDisplayName("my space " + number);
    space.setPrettyName(space.getDisplayName());
    space.setRegistration(Space.OPEN);
    space.setDescription("add new space " + number);
    space.setVisibility(Space.PUBLIC);
    space.setRegistration(Space.VALIDATION);
    space.setGroupId("/spaces/space" + number);
    String[] managers = new String[] { creator };
    String[] members = new String[] { creator };
    space.setManagers(managers);
    space.setMembers(members);
    space.setUrl(space.getPrettyName());
    this.spaceService.createSpace(space, creator);
    return space;
  }

  private void uploadUserBanner(String user) throws Exception {
    startSessionAs(user);
    String uploadId = "testtest";
    byte[] formData = ("name=banner&value=" + uploadId).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    URL resource = getClass().getClassLoader().getResource("blank.gif");
    uploadService.createUploadResource(uploadId, resource.getFile(), "banner.png", "image/png");
    ContainerResponse response = service("PATCH", getURLResource("users/" + user), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    endSession();
  }

  private void uploadUserAvatar(String user) throws Exception {
    uploadUserAvatar(user, "blank.gif");
  }

  private void uploadUserAvatar(String user, String resourceName) throws Exception {
    startSessionAs(user);
    String uploadId = resourceName;
    byte[] formData = ("name=avatar&value=" + uploadId).getBytes();
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    URL resource = getClass().getClassLoader().getResource(resourceName);
    uploadService.createUploadResource(uploadId, resource.getFile(), resourceName, "image/png");
    ContainerResponse response = service("PATCH", getURLResource("users/" + user), "", headers, formData);
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    endSession();
  }

  public void testDeleteUserDeletesItsStoredTokens() throws Exception {
    startSessionAs("root", true);
    User user = organizationService.getUserHandler().createUserInstance("token.owner");
    user.setFirstName("Token");
    user.setLastName("Owner");
    user.setEmail("token.owner@exoplatform.com");
    user.setPassword("Passw0rd!");
    organizationService.getUserHandler().createUser(user, true);

    ContainerResponse response = service("DELETE", getURLResource("users/token.owner"), "", null, null, "root");

    assertEquals(200, response.getStatus());
    assertNull(organizationService.getUserHandler().findUserByName("token.owner", UserStatus.ANY));
    verify(cookieTokenService).deleteTokensOfUser("token.owner");
  }

  public void testAccountWritesRequireConfirmedSession() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);

    byte[] userData = ("{\"username\":\"guarded.user\",\"password\":\"Passw0rd!\",\"email\":\"guarded.user@exoplatform.com\","
        + "\"firstname\":\"Guarded\",\"lastname\":\"User\"}").getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> jsonHeaders = new MultivaluedMapImpl();
    jsonHeaders.putSingle("content-type", "application/json");
    jsonHeaders.putSingle("content-length", "" + userData.length);
    ContainerResponse response = service("POST", getURLResource("users"), "", jsonHeaders, userData, "root");
    assertOtpRequired(response);
    assertNull(organizationService.getUserHandler().findUserByName("guarded.user", UserStatus.ANY));

    response = service("DELETE", getURLResource("users/john"), "", null, null, "root");
    assertOtpRequired(response);
    assertNotNull(organizationService.getUserHandler().findUserByName("john", UserStatus.ANY));

    byte[] users = "[\"john\"]".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
    listHeaders.putSingle("content-type", "application/json");
    response = service("PATCH", getURLResource("users/bulk/disable"), "", listHeaders, users, "root");
    assertOtpRequired(response);
    assertTrue(organizationService.getUserHandler().findUserByName("john", UserStatus.ANY).isEnabled());
    response = service("PATCH", getURLResource("users/bulk/enable"), "", listHeaders, users, "root");
    assertOtpRequired(response);
    // Sending the onboarding email alters no account
    response = service("PATCH", getURLResource("users/bulk/onboard"), "", listHeaders, users, "root");
    assertNotOtpRequired(response);

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    Object firstName = identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.FIRST_NAME);
    response = service("PATCH", getURLResource("users/john"), "", formHeaders, "name=firstName&value=Johnny".getBytes(), "root");
    assertOtpRequired(response);
    assertEquals(firstName, identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.FIRST_NAME));

    response = getResponseAs("PATCH", "/v1/social/users/john/profile", "{\"firstname\":\"Johnny\"}", "root");
    assertOtpRequired(response);
    response = getResponseAs("PATCH",
                             "/v1/social/users/john/profile/properties",
                             "[{\"propertyName\":\"firstName\",\"value\":\"Johnny\",\"children\":[]}]",
                             "root");
    assertOtpRequired(response);
  }

  public void testAccountWritesPassFromConfirmedSession() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    confirmedSessionUser = "root";

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=firstName&value=Johnny".getBytes(),
                                         "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    byte[] users = "[\"john\"]".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
    listHeaders.putSingle("content-type", "application/json");
    try {
      response = service("PATCH", getURLResource("users/bulk/disable"), "", listHeaders, users, "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("john"), response.getEntity());
      assertFalse(organizationService.getUserHandler().findUserByName("john", UserStatus.ANY).isEnabled());
      response = service("PATCH", getURLResource("users/bulk/enable"), "", listHeaders, users, "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("john"), response.getEntity());
      assertTrue(organizationService.getUserHandler().findUserByName("john", UserStatus.ANY).isEnabled());
    } finally {
      organizationService.getUserHandler().setEnabled("john", true, true);
    }

    // A confirmation of another user does not count
    confirmedSessionUser = "mary";
    response = service("PATCH", getURLResource("users/john"), "", formHeaders, "name=firstName&value=John".getBytes(), "root");
    assertOtpRequired(response);
  }

  public void testOwnProfileIsNeverGuarded() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=firstName&value=Johnny".getBytes(),
                                         "john");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    response = getResponseAs("PATCH", "/v1/social/users/john/profile", "{\"firstname\":\"John\"}", "john");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
  }

  public void testProfileGuardRunsAfterCallerCheck() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("mary");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=firstName&value=Johnny".getBytes(),
                                         "mary");
    assertEquals(401, response.getStatus());
  }

  public void testImportStartRequiresConfirmedSessionButNotProgressNorClean() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");

    ContainerResponse response = service("POST", getURLResource("users/csv"), "", headers, "sync=true".getBytes(), "root");
    assertEquals(400, response.getStatus());
    assertEquals("UPLOAD_ID:MANDATORY", response.getEntity());

    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=guarded&sync=true".getBytes(), "root");
    assertOtpRequired(response);

    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=guarded&progress=true".getBytes(), "root");
    assertEquals(404, response.getStatus());

    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=guarded&clean=true".getBytes(), "root");
    assertEquals(204, response.getStatus());
  }

  /**
   * The import is started with the id of the session of the request that
   * starts it, synchronous or in the background, so that the session goes on
   * when the import changes the email of the caller's own account; the
   * progress and clean requests start none
   */
  public void testImportIsStartedWithTheSessionOfItsRequest() throws Exception {
    startSessionAs("root", true);
    UserImportService importService = mock(UserImportService.class);
    removeResource(UserRest.class);
    registry(new UserRest(userACL,
                          organizationService,
                          identityManager,
                          relationshipManager,
                          userStateService,
                          spaceService,
                          uploadService,
                          userExportService,
                          importService,
                          imageThumbnailService,
                          profilePropertyServiceSpy,
                          passwordRecoveryService,
                          localeConfigService,
                          settingService,
                          otpService,
                          accountKindService,
                          profileFormFieldService,
                          cookieTokenService,
                          remindPasswordTokenService,
                          onboardingTokenService));
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");

    ContainerResponse response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=sync-import&sync=true".getBytes(), "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    // The id of the mock request's session, in the WS test framework
    verify(importService).importUsers(eq("sync-import"),
                                      eq("root"),
                                      any(Locale.class),
                                      anyString(),
                                      eq(true),
                                      eq("MockSessionId"));

    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=async-import&sync=false".getBytes(), "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(importService).importUsers(eq("async-import"),
                                      eq("root"),
                                      any(Locale.class),
                                      anyString(),
                                      eq(false),
                                      eq("MockSessionId"));

    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=sync-import&progress=true".getBytes(), "root");
    assertEquals(404, response.getStatus());
    response = service("POST", getURLResource("users/csv"), "", headers, "uploadId=sync-import&clean=true".getBytes(), "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(importService, times(2)).importUsers(anyString(), anyString(), any(Locale.class), anyString(), anyBoolean(), any());
  }

  public void testSwitchedOffConfirmationLetsAccountWritesThrough() throws Exception {
    startSessionAs("root", true);
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=firstName&value=John".getBytes(),
                                         "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
  }

  /**
   * The email change validates the code of the email change method whatever
   * the client names, bound to the address being set, beside the code sent to
   * the current address, and consumes both once the change is written: a code
   * that confirmed one change cannot confirm another, and a refused request
   * burns nothing
   */
  public void testEmailChangeIsBoundToEmailChangeMethodAndConsumedAfterTheWrite() throws Exception {
    startSessionAs("john");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "WRONG_FORMAT");
    ContainerResponse response = getResponse("PATCH",
                                             "/v1/social/users/john/profile?otpMethod=sms&otpCode=123&currentOtpCode=777",
                                             data.toString());
    assertEquals(400, response.getStatus());
    verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());

    data.put(ProfileEntity.EMAIL, "john.new@platform.com");
    response = getResponse("PATCH",
                           "/v1/social/users/john/profile?otpMethod=sms&otpCode=123&currentOtpCode=777",
                           data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(otpService, never()).validateOtp(eq("john"), eq("sms"), anyString());
    verify(otpService, never()).validateOtp(eq("john"), eq("email"), eq("123"));
    verify(otpService, atLeastOnce()).validateOtp("john", "email", "777");
    verify(otpService).validateOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
    verify(otpService).consumeOtp("john", "email", "777");

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=john.other@platform.com&otpMethod=sms&otpCode=456&currentOtpCode=888".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(otpService).validateOtp("john", "email", "888");
    verify(otpService).validateOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
    verify(otpService).consumeOtp("john", "email", "888");
  }

  public void testEmailChangeRefusedByTheCodeConsumesNothing() throws Exception {
    startSessionAs("john");
    doThrow(new IllegalAccessException()).when(otpService)
                                         .validateOtp("john", EmailChangeOtpPlugin.NAME, "000:john.new@platform.com");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.new@platform.com");
    ContainerResponse response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=000&currentOtpCode=777", data.toString());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:OTP_CODE_WRONG", response.getEntity());
    verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());
  }

  /**
   * A code sent to one address confirms a change to that address only, on
   * both endpoints that change the email: the OTP service, which compares the
   * stored value, answers here as it does for a code bound to
   * john.new@platform.com
   */
  public void testEmailChangeCodeConfirmsTheAddressItWasSentToOnly() throws Exception {
    startSessionAs("john");
    String sentTo = EmailChangeOtpPlugin.bindCode("123", "john.new@platform.com");
    doThrow(new IllegalAccessException()).when(otpService)
                                         .validateOtp(eq("john"),
                                                      eq(EmailChangeOtpPlugin.NAME),
                                                      argThat(value -> !sentTo.equals(value)));
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "shared.mailbox@platform.com");
    ContainerResponse response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=123&currentOtpCode=777", data.toString());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:OTP_CODE_WRONG", response.getEntity());

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=shared.mailbox@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:OTP_CODE_WRONG", response.getEntity());
    verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());
    assertFalse("shared.mailbox@platform.com".equals(organizationService.getUserHandler().findUserByName("john").getEmail()));

    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, sentTo);
  }

  /**
   * The code of an email change goes to the new address, through the email
   * change method, never through the generic send that mails the address of
   * the account
   */
  public void testSendEmailChangeCodeSendsToTheNewAddress() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    startSessionAs("john");
    ContainerResponse response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    assertEquals(List.of("john.new@platform.com"), emailChangeCodesSentTo);
    verify(emailChangeOtpPlugin).generateOtpCode(eq("john"), eq("john.new@platform.com"), any());
    verify(emailChangeOtpPlugin, never()).generateOtpCode(anyString());
    verify(otpService, never()).sendOtpCode(anyString(), anyString());
  }

  /**
   * No code is sent for another user, to an invalid address or to an address
   * another user of this platform has; the send lock of the user answers 429
   */
  public void testSendEmailChangeCodeRefusals() throws Exception {
    mockEmailChangeOtpPlugin();
    startSessionAs("root");
    ContainerResponse response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals("Not even an administrator sends the code of another user", 401, response.getStatus());
    assertFalse("No lock is taken for another user", emailChangeSendLocked.get());

    startSessionAs("john");
    response = sendEmailChangeCode("john", "WRONG_FORMAT");
    assertEquals(400, response.getStatus());
    assertTrue(String.valueOf(response.getEntity()).startsWith("EMAIL:"));
    emailChangeSendLocked.set(false);
    response = sendEmailChangeCode("john", "");
    assertEquals(400, response.getStatus());
    emailChangeSendLocked.set(false);

    UserHandler userHandler = organizationService.getUserHandler();
    User mary = userHandler.findUserByName("mary");
    String maryEmail = mary.getEmail();
    mary.setEmail("mary.taken@platform.com");
    userHandler.saveUser(mary, false);
    try {
      response = sendEmailChangeCode("john", "mary.taken@platform.com");
      assertEquals(401, response.getStatus());
      assertEquals("EMAIL:ALREADY_EXISTS", response.getEntity());
    } finally {
      mary.setEmail(maryEmail);
      userHandler.saveUser(mary, false);
    }
    assertTrue(emailChangeCodesSentTo.isEmpty());

    response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals(429, response.getStatus());
    assertTrue(emailChangeCodesSentTo.isEmpty());
  }

  /**
   * The address is checked under the send lock: a refused request takes the
   * lock, and the next request within the send interval answers 429 whatever
   * its address, so the "already used" answer is rate-limited like a send
   */
  public void testSendEmailChangeCodeChecksTheAddressUnderTheSendLock() throws Exception {
    mockEmailChangeOtpPlugin();
    startSessionAs("john");
    ContainerResponse response = sendEmailChangeCode("john", "WRONG_FORMAT");
    assertEquals(400, response.getStatus());
    assertTrue("A refused request takes the send lock", emailChangeSendLocked.get());

    response = sendEmailChangeCode("john", "ANOTHER_WRONG_FORMAT");
    assertEquals("The address of a throttled request is not checked", 429, response.getStatus());
    response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals(429, response.getStatus());
    assertTrue(emailChangeCodesSentTo.isEmpty());
  }

  public void testSendEmailChangeCodeWithoutTheMethodFails() throws Exception {
    when(otpService.getOtpPlugins()).thenReturn(Collections.emptyList());
    startSessionAs("john");
    ContainerResponse response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals(500, response.getStatus());
  }

  /**
   * No email change without the code sent to the current address, on both
   * endpoints that change the email: a missing or wrong one is refused before
   * the code of the new address is looked at, consumes nothing and leaves the
   * address of the account as it was
   */
  public void testEmailChangeNeedsTheCurrentAddressCode() throws Exception {
    startSessionAs("john");
    String formerEmail = organizationService.getUserHandler().findUserByName("john").getEmail();
    doThrow(new IllegalAccessException()).when(otpService).validateOtp("john", "email", "000");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.new@platform.com");
    ContainerResponse response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=123", data.toString());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_MANDATORY", response.getEntity());
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=123&currentOtpCode=000", data.toString());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_WRONG", response.getEntity());

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=john.new@platform.com&otpCode=123".getBytes());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_MANDATORY", response.getEntity());
    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=000".getBytes());
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_WRONG", response.getEntity());

    verify(otpService, never()).validateOtp(eq("john"), eq(EmailChangeOtpPlugin.NAME), any());
    verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());
    assertEquals(formerEmail, organizationService.getUserHandler().findUserByName("john").getEmail());
  }

  /**
   * No code goes to a new address before the current one is proven: a
   * missing or wrong code of the current address is refused before the send
   * lock is taken and the address checked
   */
  public void testSendEmailChangeCodeNeedsTheCurrentAddressCode() throws Exception {
    mockEmailChangeOtpPlugin();
    startSessionAs("john");
    doThrow(new IllegalAccessException()).when(otpService).validateOtp("john", "email", "000");
    ContainerResponse response = sendEmailChangeCode("john", "john.new@platform.com", null);
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_MANDATORY", response.getEntity());
    response = sendEmailChangeCode("john", "john.new@platform.com", "000");
    assertEquals(400, response.getStatus());
    assertEquals("EMAIL:CURRENT_OTP_CODE_WRONG", response.getEntity());
    assertFalse("No lock is taken before the current address is proven", emailChangeSendLocked.get());
    assertTrue(emailChangeCodesSentTo.isEmpty());

    response = sendEmailChangeCode("john", "john.new@platform.com", "777");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(otpService).validateOtp("john", "email", "777");
    assertEquals(List.of("john.new@platform.com"), emailChangeCodesSentTo);
  }

  /**
   * Once the change is written, the former address is told of it, on both
   * endpoints; an address that differs by case or spaces only is no change of
   * mailbox and is told nothing
   */
  public void testEmailChangeNoticesTheFormerAddress() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    startSessionAs("john");
    String formerEmail = identityManager.getOrCreateUserIdentity("john").getProfile().getEmail();
    assertNotNull(formerEmail);
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(emailChangeOtpPlugin).sendChangeNotice("john", formerEmail);

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "JOHN.NEW@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(emailChangeOtpPlugin, never()).sendChangeNotice("john", "john.new@platform.com");

    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=789&currentOtpCode=999", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(emailChangeOtpPlugin).sendChangeNotice("john", "JOHN.NEW@platform.com");
    verify(emailChangeOtpPlugin, times(2)).sendChangeNotice(eq("john"), anyString());
  }

  /**
   * An email change ends the password reset links and the remember-me tokens
   * of that account, on both endpoints that change the email, and no other
   * account's
   */
  public void testEmailChangeEndsResetLinksAndRememberMeTokensOfTheAccount() throws Exception {
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(remindPasswordTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", "");

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(remindPasswordTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService, times(2)).deleteTokensByUsernameAndType("john", "");
    verify(remindPasswordTokenService, never()).deleteTokensByUsernameAndType(eq("mary"), anyString());
    verify(onboardingTokenService, never()).deleteTokensByUsernameAndType(eq("mary"), anyString());
    verify(cookieTokenService, never()).deleteTokensByUsernameAndType(eq("mary"), anyString());
    verifyNoMoreInteractions(remindPasswordTokenService, onboardingTokenService, cookieTokenService);
  }

  /**
   * A failure while deleting the password reset links does not skip the
   * onboarding links nor the remember-me tokens, and the change still answers
   * 204
   */
  public void testEmailChangeDeletesRememberMeTokensWhenResetLinksDeletionFails() throws Exception {
    startSessionAs("john");
    doThrow(new IllegalStateException("forgot-password deletion failed")).when(remindPasswordTokenService)
                                                                         .deleteTokensByUsernameAndType("john",
                                                                                                        CookieTokenService.FORGOT_PASSWORD_TOKEN);
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(remindPasswordTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", "");
  }

  /**
   * A failure while deleting the onboarding links does not skip the other
   * deletions nor the update, and the change still answers 204
   */
  public void testEmailChangeCompletesWhenOnboardingLinksDeletionFails() throws Exception {
    startSessionAs("john");
    doThrow(new IllegalStateException("onboarding deletion failed")).when(onboardingTokenService)
                                                                    .deleteTokensByUsernameAndType("john",
                                                                                                   CookieTokenService.ONBOARD_TOKEN);
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    assertEquals("john.new@platform.com", identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
    verify(remindPasswordTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", "");
  }

  /**
   * A failure while deleting the remember-me tokens does not turn the change
   * into an error: both codes are still consumed and the former address is
   * still told of the change
   */
  public void testEmailChangeCompletesWhenRememberMeTokensDeletionFails() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    startSessionAs("john");
    String formerEmail = identityManager.getOrCreateUserIdentity("john").getProfile().getEmail();
    assertNotNull(formerEmail);
    doThrow(new IllegalStateException("remember-me deletion failed")).when(cookieTokenService)
                                                                     .deleteTokensByUsernameAndType("john", "");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(cookieTokenService).deleteTokensByUsernameAndType("john", "");
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
    verify(otpService).consumeOtp("john", "email", "777");
    verify(emailChangeOtpPlugin).sendChangeNotice("john", formerEmail);
  }

  /**
   * An email change ends the other sessions of the account on both endpoints
   * that change the email, keeps the session of the request that made it, ends
   * no session of another account, and does it once the new address is stored
   */
  public void testEmailChangeEndsTheOtherSessionsAndKeepsTheRequestOne() throws Exception {
    List<String> emailsStoredAtRevocation = new ArrayList<>();
    doAnswer(invocation -> {
      emailsStoredAtRevocation.add(identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
      return null;
    }).when(sessionRevocationService).revokeSessions(anyString(), nullable(String.class));
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    // The id of the mock request's session, in the WS test framework
    verify(sessionRevocationService).revokeSessions("john", "MockSessionId");

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verify(sessionRevocationService, never()).revokeSessions(eq("mary"), nullable(String.class));
    verifyNoMoreInteractions(sessionRevocationService);
    assertEquals(List.of("john.new@platform.com", "john.other@platform.com"), emailsStoredAtRevocation);
  }

  /**
   * The id passed is the one of the session of the request the endpoint
   * receives, on both endpoints; a request that has no session, or no
   * request at all, keeps none, and the endpoint opens no session to keep
   */
  public void testEmailChangeKeepsTheSessionOfItsRequestOnly() throws Exception {
    startSessionAs("john");
    HttpSession session = mock(HttpSession.class);
    when(session.getId()).thenReturn("browser-session");
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getLocale()).thenReturn(Locale.ENGLISH);
    when(request.getSession(false)).thenReturn(session);

    Response response = userRest.updateUserProfileAttribute(request,
                                                            "john",
                                                            "email",
                                                            "john.new@platform.com",
                                                            null,
                                                            "123",
                                                            "777");
    assertEquals(204, response.getStatus());
    response = userRest.updateUserProfileAttributes(request,
                                                    "john",
                                                    null,
                                                    "456",
                                                    "888",
                                                    new ProfileEntity().setEmail("john.other@platform.com"));
    assertEquals(204, response.getStatus());
    verify(sessionRevocationService, times(2)).revokeSessions("john", "browser-session");
    verifyNoMoreInteractions(sessionRevocationService);

    when(request.getSession(false)).thenReturn(null);
    response = userRest.updateUserProfileAttribute(request, "john", "email", "john.third@platform.com", null, "789", "999");
    assertEquals(204, response.getStatus());
    response = userRest.updateUserProfileAttributes(request,
                                                    "john",
                                                    null,
                                                    "111",
                                                    "222",
                                                    new ProfileEntity().setEmail("john.fourth@platform.com"));
    assertEquals(204, response.getStatus());
    verify(sessionRevocationService, times(2)).revokeSessions("john", null);
    verify(request, never()).getSession();
    verify(request, never()).getSession(true);

    response = userRest.updateUserProfileAttribute(null, "john", "email", "john.fifth@platform.com", null, "333", "444");
    assertEquals(204, response.getStatus());
    verify(sessionRevocationService, times(3)).revokeSessions("john", null);
    verifyNoMoreInteractions(sessionRevocationService);
  }

  /**
   * The sessions are ended under the login as the account stores it, on both
   * endpoints, whatever the spelling the request names the account by, and the
   * account's own change keeps the session of its request
   */
  public void testEmailChangeEndsTheSessionsUnderTheLoginAsStored() throws Exception {
    changeEmailOfJohnSpelledWithACapital("sessions");
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verifyNoMoreInteractions(sessionRevocationService);
  }

  /**
   * The password reset links, the onboarding links and the remember-me tokens
   * are deleted under the login as the account stores it, on both endpoints,
   * whatever the spelling the request names the account by
   */
  public void testEmailChangeDeletesTheLinksUnderTheLoginAsStored() throws Exception {
    changeEmailOfJohnSpelledWithACapital("links");
    verify(remindPasswordTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService, times(2)).deleteTokensByUsernameAndType("john", "");
    verifyNoMoreInteractions(remindPasswordTokenService, onboardingTokenService, cookieTokenService);
  }

  /**
   * An organization that cannot be read once the new email is written leaves
   * the login as the request gave it: the change still completes, deleting
   * the links and ending the sessions under it, on both endpoints
   */
  public void testEmailChangeCompletesWhenTheStoredLoginCannotBeRead() throws Exception {
    AtomicBoolean written = new AtomicBoolean();
    IdentityManager recordingIdentityManager = spy(identityManager);
    doAnswer(invocation -> {
      written.set(true);
      return invocation.callRealMethod();
    }).when(recordingIdentityManager).updateProfile(any(Profile.class), anyString(), anyBoolean());
    UserHandler failingHandler = spy(organizationService.getUserHandler());
    doAnswer(invocation -> {
      if (written.get()) {
        throw new IllegalStateException("organization unavailable");
      }
      return invocation.callRealMethod();
    }).when(failingHandler).findUserByName(anyString(), any(UserStatus.class));
    OrganizationService failingService = mock(OrganizationService.class);
    when(failingService.getUserHandler()).thenReturn(failingHandler);
    registerUserRestWith(passwordRecoveryService, failingService, recordingIdentityManager);
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    written.set(false);
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    verify(remindPasswordTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.FORGOT_PASSWORD_TOKEN);
    verify(onboardingTokenService, times(2)).deleteTokensByUsernameAndType("john", CookieTokenService.ONBOARD_TOKEN);
    verify(cookieTokenService, times(2)).deleteTokensByUsernameAndType("john", "");
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
    verify(otpService).consumeOtp("john", "email", "888");
  }

  /**
   * A change an administrator makes on another account keeps none of its
   * sessions, whichever session the administrator's request holds, on both
   * endpoints; so does a change made by an administrator whose own account is
   * not stored
   */
  public void testEmailChangeOfAnotherAccountKeepsNoSession() throws Exception {
    startSessionAs("root", true);
    changeEmailOnBothEndpoints("mary", "mary.new@platform.com", "mary.other@platform.com");
    verify(sessionRevocationService, times(2)).revokeSessions("mary", null);
    verifyNoMoreInteractions(sessionRevocationService);

    registerUserRestAnswering("ghost", null);
    startSessionAs("ghost", true);
    changeEmailOnBothEndpoints("john", "john.new@platform.com", "john.other@platform.com");
    verify(sessionRevocationService, times(2)).revokeSessions("john", null);
    verifyNoMoreInteractions(sessionRevocationService);
  }

  /**
   * An administrator who changes the email of the account they sign in with
   * keeps the session of their request, the two logins being compared as
   * stored, however the caller's login is spelled
   */
  public void testEmailChangeOfTheOwnAccountByAnAdministratorKeepsTheSession() throws Exception {
    registerUserRestAnswering("John", "john");
    startSessionAs("John", true);
    changeEmailOnBothEndpoints("john", "john.new@platform.com", "john.other@platform.com");
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verifyNoMoreInteractions(sessionRevocationService);
  }

  /**
   * What the request wrote is committed before the sessions end, on both
   * endpoints: the new email and the deleted links, so that every sign-in the
   * former address allowed precedes the revocation
   */
  public void testTheNewEmailIsCommittedBeforeTheSessionsEnd() throws Exception {
    List<String> events = new ArrayList<>();
    ComponentRequestLifecycle transaction = mock(ComponentRequestLifecycle.class);
    doAnswer(invocation -> events.add("commit")).when(transaction).endRequest(any());
    IdentityManager recordingIdentityManager = spy(identityManager);
    doAnswer(invocation -> {
      events.add("write");
      return invocation.callRealMethod();
    }).when(recordingIdentityManager).updateProfile(any(Profile.class), anyString(), anyBoolean());
    doAnswer(invocation -> events.add("links")).when(remindPasswordTokenService).deleteTokensByUsernameAndType(anyString(),
                                                                                                           anyString());
    doAnswer(invocation -> events.add("links")).when(onboardingTokenService).deleteTokensByUsernameAndType(anyString(),
                                                                                                         anyString());
    doAnswer(invocation -> events.add("links")).when(cookieTokenService).deleteTokensByUsernameAndType(anyString(), anyString());
    doAnswer(invocation -> events.add("revoke")).when(sessionRevocationService)
                                                .revokeSessions(anyString(), nullable(String.class));
    getContainer().registerComponentInstance("emailChangeTransaction", transaction);
    try {
      // The request's life cycle takes the component in
      end();
      begin();
      events.clear();
      registerUserRestWith(passwordRecoveryService, organizationService, recordingIdentityManager);
      startSessionAs("john");
      changeEmailOnBothEndpoints("john", "john.new@platform.com", "john.other@platform.com");

      List<String> change = List.of("write", "links", "links", "links", "commit", "revoke");
      List<String> bothChanges = new ArrayList<>(change);
      bothChanges.addAll(change);
      assertEquals(bothChanges, events);
    } finally {
      getContainer().unregisterComponent("emailChangeTransaction");
    }
  }

  /**
   * A failure to restart the transactions of the request still ends the
   * sessions, on both endpoints, and the failure reaches the caller as a server
   * error
   */
  public void testTheSessionsEndWhenTheRestartFails() throws Exception {
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    try (MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
      lifeCycle.when(() -> RequestLifeCycle.restartTransaction()).thenThrow(new IllegalStateException("restart failed"));
      ContainerResponse response = service("PATCH",
                                           getURLResource("users/john"),
                                           "",
                                           formHeaders,
                                           "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
      assertEquals(500, response.getStatus());
      response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
      assertEquals(500, response.getStatus());
    }
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verifyNoMoreInteractions(sessionRevocationService);
  }

  /**
   * A failure to restart the transactions of the request does not stop the end
   * of the change, on both endpoints: the sessions end, then each code is
   * consumed once and the former address is told once, in that order, since
   * the new address may be stored already; the failure then reaches the caller
   * as a server error
   */
  public void testTheCodesAreConsumedAndTheFormerAddressToldWhenTheRestartFails() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    startSessionAs("john");
    String formerEmail = identityManager.getOrCreateUserIdentity("john").getProfile().getEmail();
    assertNotNull(formerEmail);
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    try (MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
      lifeCycle.when(() -> RequestLifeCycle.restartTransaction()).thenThrow(new IllegalStateException("restart failed"));
      ContainerResponse response = service("PATCH",
                                           getURLResource("users/john"),
                                           "",
                                           formHeaders,
                                           "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
      assertEquals(500, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).contains("restart failed"));
      verify(sessionRevocationService).revokeSessions("john", "MockSessionId");
      verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
      verify(otpService).consumeOtp("john", "email", "777");
      verify(emailChangeOtpPlugin).sendChangeNotice("john", formerEmail);
      InOrder inOrder = inOrder(sessionRevocationService, otpService, emailChangeOtpPlugin);
      inOrder.verify(sessionRevocationService).revokeSessions("john", "MockSessionId");
      inOrder.verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
      inOrder.verify(otpService).consumeOtp("john", "email", "777");
      inOrder.verify(emailChangeOtpPlugin).sendChangeNotice("john", formerEmail);

      response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
      assertEquals(500, response.getStatus());
    }
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    verify(otpService, times(4)).consumeOtp(anyString(), anyString(), anyString());
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
    verify(otpService).consumeOtp("john", "email", "888");
    verify(emailChangeOtpPlugin, times(2)).sendChangeNotice(eq("john"), anyString());
    verify(emailChangeOtpPlugin).sendChangeNotice("john", "john.new@platform.com");
  }

  /**
   * A failure while consuming a code after a failure to restart the
   * transactions of the request does not hide it, on both endpoints: both codes
   * are still consumed, the sessions have ended, the failure of the restart is
   * the one the caller gets and the one logged, and the failure of the
   * consumption is attached to it as suppressed
   */
  public void testTheRestartFailureIsTheOneReportedWhenTheCodesConsumptionFailsToo() throws Exception {
    startSessionAs("john");
    when(otpService.consumeOtp(eq("john"), eq("email"), anyString())).thenThrow(new IllegalStateException("consumption failed"));
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    Logger logger = (Logger) LoggerFactory.getLogger(UserRest.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    try {
      try (MockedStatic<RequestLifeCycle> lifeCycle = mockStatic(RequestLifeCycle.class)) {
        // A new failure for each request: a shared one would collect the
        // suppressed failures of both
        lifeCycle.when(() -> RequestLifeCycle.restartTransaction()).thenAnswer(invocation -> {
          throw new IllegalStateException("restart failed");
        });
        ContainerResponse response = service("PATCH",
                                             getURLResource("users/john"),
                                             "",
                                             formHeaders,
                                             "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
        assertEquals(500, response.getStatus());
        String entity = String.valueOf(response.getEntity());
        assertTrue(entity, entity.contains("restart failed"));
        assertFalse(entity, entity.contains("consumption failed"));
        verify(sessionRevocationService).revokeSessions("john", "MockSessionId");
        verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
        verify(otpService).consumeOtp("john", "email", "777");

        response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
        assertEquals(500, response.getStatus());
      }
      verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
      verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
      verify(otpService).consumeOtp("john", "email", "888");

      // The profile endpoint logs the failure it answers with
      List<ILoggingEvent> logged = appender.list.stream()
                                                .filter(event -> event.getLevel() == Level.ERROR
                                                    && event.getFormattedMessage().contains("Error updating user"))
                                                .toList();
      assertEquals(logged.toString(), 1, logged.size());
      IThrowableProxy thrown = logged.get(0).getThrowableProxy();
      assertNotNull(thrown);
      assertEquals("restart failed", thrown.getMessage());
      assertEquals(1, thrown.getSuppressed().length);
      assertEquals("consumption failed", thrown.getSuppressed()[0].getMessage());
    } finally {
      logger.detachAppender(appender);
    }
  }

  /**
   * When the transactions of the request restart, a failure while consuming
   * the codes still reaches the caller as a server error, and the sessions have
   * ended before the codes are consumed
   */
  public void testACodesConsumptionFailureReachesTheCallerWhenTheRestartSucceeds() throws Exception {
    startSessionAs("john");
    when(otpService.consumeOtp(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("consumption failed"));
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(500, response.getStatus());
    String entity = String.valueOf(response.getEntity());
    assertTrue(entity, entity.contains("consumption failed"));
    verify(sessionRevocationService).revokeSessions("john", "MockSessionId");
  }

  /**
   * A missing session revocation service ends no session and is logged as an
   * error, on both endpoints, without the failure a call on a missing service
   * raises; the change itself still completes
   */
  public void testEmailChangeLogsAnErrorWhenTheSessionRevocationServiceIsAbsent() throws Exception {
    getContainer().unregisterComponent(SessionRevocationService.class);
    Logger logger = (Logger) LoggerFactory.getLogger(UserRest.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    try {
      startSessionAs("john");
      MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
      formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
      ContainerResponse response = service("PATCH",
                                           getURLResource("users/john"),
                                           "",
                                           formHeaders,
                                           "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
      assertEquals("john.new@platform.com", identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
      JSONObject data = new JSONObject();
      data.put(ProfileEntity.EMAIL, "john.other@platform.com");
      response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
      assertEquals("john.other@platform.com", identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());

      List<ILoggingEvent> logged = new ArrayList<>(appender.list);
      List<ILoggingEvent> errors = logged.stream().filter(event -> event.getLevel() == Level.ERROR).toList();
      assertEquals(logged.toString(), 2, errors.size());
      errors.forEach(event -> {
        assertTrue(event.getFormattedMessage(), event.getFormattedMessage().contains("session revocation service is absent"));
        assertNull(event.getThrowableProxy());
      });
      assertTrue(logged.stream().noneMatch(event -> event.getFormattedMessage().contains("could not be ended")));
    } finally {
      logger.detachAppender(appender);
    }
  }

  /**
   * A failure while ending the other sessions does not turn the change into an
   * error, on both endpoints: the new address is stored, both codes are still
   * consumed and the former address is still told of the change
   */
  public void testEmailChangeCompletesWhenTheSessionsRevocationFails() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    startSessionAs("john");
    String formerEmail = identityManager.getOrCreateUserIdentity("john").getProfile().getEmail();
    assertNotNull(formerEmail);
    doThrow(new IllegalStateException("sessions revocation failed")).when(sessionRevocationService)
                                                                    .revokeSessions(anyString(), nullable(String.class));
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(sessionRevocationService).revokeSessions("john", "MockSessionId");
    assertEquals("john.new@platform.com", identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "123:john.new@platform.com");
    verify(otpService).consumeOtp("john", "email", "777");
    verify(emailChangeOtpPlugin).sendChangeNotice("john", formerEmail);

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.other@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    verify(sessionRevocationService, times(2)).revokeSessions("john", "MockSessionId");
    assertEquals("john.other@platform.com", identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
    verify(otpService).consumeOtp("john", EmailChangeOtpPlugin.NAME, "456:john.other@platform.com");
    verify(otpService).consumeOtp("john", "email", "888");
    verify(cookieTokenService, times(2)).deleteTokensByUsernameAndType("john", "");
  }

  /**
   * An email change refused after its codes were accepted, because the address
   * is not editable, stores nothing and ends no session, on both endpoints
   */
  public void testEmailChangeNotStoredEndsNoSession() throws Exception {
    // john and root are administrators in the test organization, whom the
    // editable check exempts: the lock test acts as mary
    ProfilePropertySetting emailSetting = getStoredSetting(Profile.EMAIL);
    boolean emailEditable = emailSetting.isEditable();
    String formerEmail = identityManager.getOrCreateUserIdentity("mary").getProfile().getEmail();
    try {
      setEditable(emailSetting, false);
      startSessionAs("mary");
      MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
      formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
      ContainerResponse response = service("PATCH",
                                           getURLResource("users/mary"),
                                           "",
                                           formHeaders,
                                           "name=email&value=mary.new@platform.com&otpCode=123&currentOtpCode=777".getBytes(),
                                           "mary");
      assertEquals(401, response.getStatus());
      JSONObject data = new JSONObject();
      data.put(ProfileEntity.EMAIL, "mary.new@platform.com");
      response = getResponseAs("PATCH", "/v1/social/users/mary/profile?otpCode=123&currentOtpCode=777", data.toString(), "mary");
      assertEquals(401, response.getStatus());

      verify(otpService, atLeastOnce()).validateOtp("mary", EmailChangeOtpPlugin.NAME, "123:mary.new@platform.com");
      verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());
      verifyNoInteractions(remindPasswordTokenService, onboardingTokenService, cookieTokenService, sessionRevocationService);
      assertEquals(formerEmail, identityManager.getOrCreateUserIdentity("mary").getProfile().getEmail());
    } finally {
      setEditable(getStoredSetting(Profile.EMAIL), emailEditable);
    }
  }

  /**
   * A refused email change, whatever the refusal, ends no token
   */
  public void testRefusedEmailChangeKeepsTheTokens() throws Exception {
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.new@platform.com");

    // no code
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com".getBytes());
    assertEquals(400, response.getStatus());
    response = getResponse("PATCH", "/v1/social/users/john/profile", data.toString());
    assertEquals(400, response.getStatus());

    // wrong codes
    doThrow(new IllegalAccessException()).when(otpService).validateOtp(anyString(), anyString(), anyString());
    response = service("PATCH",
                       getURLResource("users/john"),
                       "",
                       formHeaders,
                       "name=email&value=john.new@platform.com&otpCode=000&currentOtpCode=777".getBytes());
    assertEquals(400, response.getStatus());
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=000&currentOtpCode=777", data.toString());
    assertEquals(400, response.getStatus());

    verifyNoInteractions(remindPasswordTokenService, onboardingTokenService, cookieTokenService, sessionRevocationService);
  }

  /**
   * An account synchronized from a directory is refused with 403 on every
   * endpoint of the email change, before a code is checked, consumed or sent
   */
  public void testExternalUserCannotChangeTheEmail() throws Exception {
    EmailChangeOtpPlugin emailChangeOtpPlugin = mockEmailChangeOtpPlugin();
    OrganizationService externalOrganizationService = mock(OrganizationService.class);
    UserHandler externalUserHandler = mock(UserHandler.class);
    User externalUser = mock(User.class);
    when(externalUser.isInternalStore()).thenReturn(false);
    when(externalOrganizationService.getUserHandler()).thenReturn(externalUserHandler);
    when(externalUserHandler.findUserByName(eq("john"), any(UserStatus.class))).thenReturn(externalUser);
    registerUserRestWith(passwordRecoveryService, externalOrganizationService);
    startSessionAs("john");
    String formerEmail = identityManager.getOrCreateUserIdentity("john").getProfile().getEmail();

    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/john"),
                                         "",
                                         formHeaders,
                                         "name=email&value=john.new@platform.com&otpCode=123&currentOtpCode=777".getBytes());
    assertEquals(403, response.getStatus());

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, "john.new@platform.com");
    response = getResponse("PATCH", "/v1/social/users/john/profile?otpCode=123&currentOtpCode=777", data.toString());
    assertEquals(403, response.getStatus());

    response = sendEmailChangeCode("john", "john.new@platform.com");
    assertEquals(403, response.getStatus());

    verify(otpService, never()).validateOtp(anyString(), anyString(), anyString());
    verify(otpService, never()).consumeOtp(anyString(), anyString(), anyString());
    verify(emailChangeOtpPlugin, never()).generateOtpCode(anyString(), any(), any());
    verifyNoInteractions(remindPasswordTokenService, onboardingTokenService, cookieTokenService, sessionRevocationService);
    assertEquals(formerEmail, identityManager.getOrCreateUserIdentity("john").getProfile().getEmail());
  }

  /**
   * Changes the email of an account through the single property endpoint, then
   * through the profile endpoint, as the user of the current session, naming
   * the account as given
   */
  private void changeEmailOnBothEndpoints(String account, String firstEmail, String secondEmail) throws Exception {
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/" + account),
                                         "",
                                         formHeaders,
                                         ("name=email&value=" + firstEmail + "&otpCode=123&currentOtpCode=777").getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    JSONObject data = new JSONObject();
    data.put(ProfileEntity.EMAIL, secondEmail);
    response = getResponse("PATCH", "/v1/social/users/" + account + "/profile?otpCode=456&currentOtpCode=888", data.toString());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
  }

  /**
   * A plugin that answers as the email change method does: the send lock is
   * taken first, then the address is checked, then the code is sent when the
   * check accepts it
   */
  @SuppressWarnings("unchecked")
  private EmailChangeOtpPlugin mockEmailChangeOtpPlugin() throws Exception {
    OtpPlugin emailOtpPlugin = mock(OtpPlugin.class);
    when(emailOtpPlugin.getName()).thenReturn("email");
    EmailChangeOtpPlugin emailChangeOtpPlugin = mock(EmailChangeOtpPlugin.class);
    when(emailChangeOtpPlugin.getName()).thenReturn(EmailChangeOtpPlugin.NAME);
    when(emailChangeOtpPlugin.generateOtpCode(anyString(), any(), any())).thenAnswer(invocation -> {
      if (!emailChangeSendLocked.compareAndSet(false, true)) {
        throw new IllegalStateException();
      }
      String email = invocation.getArgument(1);
      Object refusal = ((EmailChangeOtpPlugin.AddressCheck<Object>) invocation.getArgument(2)).check(email);
      if (refusal == null) {
        emailChangeCodesSentTo.add(email);
      }
      return refusal;
    });
    when(otpService.getOtpPlugins()).thenReturn(List.of(emailOtpPlugin, emailChangeOtpPlugin));
    return emailChangeOtpPlugin;
  }

  private ContainerResponse sendEmailChangeCode(String username, String email) throws Exception {
    return sendEmailChangeCode(username, email, "777");
  }

  private ContainerResponse sendEmailChangeCode(String username, String email, String currentOtpCode) throws Exception {
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    String formData = "email=" + URLEncoder.encode(email, StandardCharsets.UTF_8);
    if (currentOtpCode != null) {
      formData += "&currentOtpCode=" + URLEncoder.encode(currentOtpCode, StandardCharsets.UTF_8);
    }
    return service("POST", getURLResource("users/" + username + "/email/otp"), "", formHeaders, formData.getBytes());
  }

  /**
   * A request-supplied property name is looked up among the stored settings,
   * never through the by-name lookup that caches every miss; names that are
   * no setting keep being stored
   */
  public void testUpdateProfileFieldNeverLooksSettingsUpByName() throws Exception {
    startSessionAs("john");
    MultivaluedMap<String, String> formHeaders = new MultivaluedMapImpl();
    formHeaders.putSingle("Content-Type", "application/x-www-form-urlencoded");
    ContainerResponse response = service("PATCH", getURLResource("users/john"), "", formHeaders, "name=aboutMe&value=Hello".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    response = service("PATCH", getURLResource("users/john"), "", formHeaders, "name=enrollmentDate&value=123".getBytes());
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());

    verify(profilePropertyServiceSpy, never()).getProfileSettingByName(anyString());
    Profile profile = identityManager.getOrCreateUserIdentity("john").getProfile();
    assertEquals("Hello", profile.getProperty(Profile.ABOUT_ME));
    assertEquals("123", profile.getProperty(Profile.ENROLLMENT_DATE));
  }

  /**
   * The onboarding email carries the administrator's message and is written
   * in the user's preferred language; the enrollment date is stamped once
   * it was sent
   */
  public void testSendOnboardingEmailWithMessageInTheUserLanguage() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(true);
    registerUserRestWith(recoveryService);
    UserProfileHandler profileHandler = organizationService.getUserProfileHandler();
    UserProfile profile = profileHandler.findUserProfileByName("john");
    if (profile == null) {
      profile = profileHandler.createUserProfileInstance("john");
    }
    profile.setAttribute(Constants.USER_LANGUAGE, "fr");
    profileHandler.saveUserProfile(profile, true);
    startSessionAs("root", true);

    ContainerResponse response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "{\"message\":\"Welcome aboard\"}", "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());

    ArgumentCaptor<Locale> locale = ArgumentCaptor.forClass(Locale.class);
    verify(recoveryService).sendOnboardingEmail(any(), locale.capture(), any(), eq("Welcome aboard"));
    assertEquals(Locale.FRENCH, locale.getValue());
    assertNotNull(identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.ENROLLMENT_DATE));

    // No body, as the row action and the bulk action send: no message, and
    // the platform's default language for an account with none stored
    profile.setAttribute(Constants.USER_LANGUAGE, null);
    profileHandler.saveUserProfile(profile, true);
    response = getResponseAs("PATCH", "/v1/social/users/onboard/mary", "", "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    verify(recoveryService).sendOnboardingEmail(any(),
                                                eq(localeConfigService.getDefaultLocaleConfig().getLocale()),
                                                any(),
                                                isNull());
  }

  public void testOnboardingEmailsLinkToTheConfiguredAddress() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(true);
    registerUserRestWith(recoveryService);
    startSessionAs("root", true);
    String previousDomain = System.getProperty("gatein.email.domain.url");
    System.setProperty("gatein.email.domain.url", "https://platform.example/");
    try {
      ContainerResponse response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "", "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
      listHeaders.putSingle("content-type", "application/json");
      response = service("PATCH",
                         getURLResource("users/bulk/onboard"),
                         "",
                         listHeaders,
                         "[\"mary\"]".getBytes(StandardCharsets.UTF_8),
                         "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("mary"), response.getEntity());
    } finally {
      System.setProperty("gatein.email.domain.url", previousDomain);
    }

    ArgumentCaptor<StringBuilder> url = ArgumentCaptor.forClass(StringBuilder.class);
    verify(recoveryService, times(2)).sendOnboardingEmail(any(), any(), url.capture(), isNull());
    url.getAllValues().forEach(link -> assertEquals("https://platform.example/portal", link.toString()));
  }

  public void testSendOnboardingEmailRefusesATooLongMessage() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    registerUserRestWith(recoveryService);
    startSessionAs("root", true);
    // The profile outlives the tests: the stamp is compared with its value
    // before the call, not with null
    Object enrollmentBefore = identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.ENROLLMENT_DATE);

    String message = "x".repeat(OnboardingEmailEntity.MESSAGE_MAX_LENGTH + 1);
    ContainerResponse response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "{\"message\":\"" + message + "\"}", "root");
    assertEquals(400, response.getStatus());
    assertEquals(UserRest.MESSAGE_TOO_LONG, response.getEntity());
    verify(recoveryService, never()).sendOnboardingEmail(any(), any(), any(), any());
    assertEquals(enrollmentBefore, identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.ENROLLMENT_DATE));

    // The text is counted, not the markup
    message = "<p>" + "x".repeat(OnboardingEmailEntity.MESSAGE_MAX_LENGTH) + "</p>";
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(true);
    response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "{\"message\":\"" + message + "\"}", "root");
    assertEquals(200, response.getStatus());
  }

  /**
   * The message is the editor's HTML: scripts and event attributes are
   * removed, the editor's formatting kept, and a message with no text is no
   * message
   */
  public void testSendOnboardingEmailSanitizesTheMessage() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(true);
    registerUserRestWith(recoveryService);
    startSessionAs("root", true);

    String message = "<p onclick=\\\"x()\\\">Hi <b>Jane</b><script>alert(1)</script></p>";
    ContainerResponse response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "{\"message\":\"" + message + "\"}", "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
    verify(recoveryService).sendOnboardingEmail(any(), any(), any(), sent.capture());
    assertTrue(sent.getValue(), sent.getValue().contains("<b>Jane</b>"));
    assertFalse(sent.getValue(), sent.getValue().contains("script"));
    assertFalse(sent.getValue(), sent.getValue().contains("onclick"));

    response = getResponseAs("PATCH", "/v1/social/users/onboard/mary", "{\"message\":\"<p>&nbsp;</p>\"}", "root");
    assertEquals(200, response.getStatus());
    verify(recoveryService).sendOnboardingEmail(any(), any(), any(), isNull());
  }

  /**
   * A failed send is reported, and stamps nothing: the account stays listed
   * among the ones to invite
   */
  public void testSendOnboardingEmailFailureIsReported() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(false);
    registerUserRestWith(recoveryService);
    startSessionAs("root", true);
    Object enrollmentBefore = identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.ENROLLMENT_DATE);

    ContainerResponse response = getResponseAs("PATCH", "/v1/social/users/onboard/john", "{\"message\":\"Hi\"}", "root");
    assertEquals(500, response.getStatus());
    assertEquals(UserRest.ONBOARDING_SEND_FAILED, response.getEntity());
    assertEquals(enrollmentBefore, identityManager.getOrCreateUserIdentity("john").getProfile().getProperty(Profile.ENROLLMENT_DATE));

    // The bulk action lists only the users whose email was sent
    byte[] users = "[\"john\",\"mary\"]".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
    listHeaders.putSingle("content-type", "application/json");
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenAnswer(invocation -> "mary".equals(((User) invocation.getArgument(0)).getUserName()));
    response = service("PATCH", getURLResource("users/bulk/onboard"), "", listHeaders, users, "root");
    assertEquals(200, response.getStatus());
    assertEquals(List.of("mary"), response.getEntity());

    // A send that throws for one user leaves that user out and does not
    // abort the batch: the next user is still emailed and listed
    // doAnswer: a when() on the already stubbed mock would run the previous answer on null arguments
    doAnswer(invocation -> {
      if ("john".equals(((User) invocation.getArgument(0)).getUserName())) {
        throw new IllegalStateException("transport down");
      }
      return true;
    }).when(recoveryService).sendOnboardingEmail(any(), any(), any(), any());
    response = service("PATCH", getURLResource("users/bulk/onboard"), "", listHeaders, users, "root");
    assertEquals(200, response.getStatus());
    assertEquals(List.of("mary"), response.getEntity());
  }

  /**
   * A row says whether its user never signed in by the social profile's last
   * login time, the source of the list's connection filter; the bulk onboard
   * sends to every such account, an external one included, and skips an
   * account that signed in once
   */
  public void testNeverConnectedAccountsAreFlaggedAndOnboardedWhateverTheirType() throws Exception {
    PasswordRecoveryService recoveryService = mock(PasswordRecoveryService.class);
    when(recoveryService.sendOnboardingEmail(any(), any(), any(), any())).thenReturn(true);
    registerUserRestWith(recoveryService);
    Profile johnProfile = identityManager.getOrCreateUserIdentity("john").getProfile();
    johnProfile.setProperty(Profile.LAST_LOGIN_TIME, System.currentTimeMillis());
    identityManager.updateProfile(johnProfile);
    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(Profile.EXTERNAL, "true");
    identityManager.updateProfile(maryProfile);
    try {
      assertNull(identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.LAST_LOGIN_TIME));
      startSessionAs("root", true);

      ContainerResponse response = service("GET", getURLResource("users?limit=10&offset=0&userType=ALL"), "", null, null);
      assertEquals(200, response.getStatus());
      Map<String, ProfileEntity> rows = new HashMap<>();
      for (Object entity : ((CollectionEntity) response.getEntity()).getEntities()) {
        ProfileEntity row = getBaseEntity(entity, ProfileEntity.class);
        rows.put(row.getUsername(), row);
      }
      assertEquals(Boolean.FALSE, rows.get("john").getNeverConnected());
      assertEquals(Boolean.TRUE, rows.get("mary").getNeverConnected());

      byte[] users = "[\"john\",\"mary\"]".getBytes(StandardCharsets.UTF_8);
      MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
      listHeaders.putSingle("content-type", "application/json");
      response = service("PATCH", getURLResource("users/bulk/onboard"), "", listHeaders, users, "root");
      assertEquals(200, response.getStatus());
      assertEquals(List.of("mary"), response.getEntity());
      ArgumentCaptor<User> sent = ArgumentCaptor.forClass(User.class);
      verify(recoveryService).sendOnboardingEmail(sent.capture(), any(), any(), any());
      assertEquals("mary", sent.getValue().getUserName());
    } finally {
      // The fixture's identities outlive the test: the other tests count
      // internal, never connected accounts
      maryProfile.removeProperty(Profile.EXTERNAL);
      identityManager.updateProfile(maryProfile);
      johnProfile.removeProperty(Profile.LAST_LOGIN_TIME);
      identityManager.updateProfile(johnProfile);
    }
  }

  /**
   * The Pending Users' Invitations tab shows "Token expired" from the row
   * alone: an invitation is expired once the onboarding link validity has
   * passed since its enrollment date, on both sides of that bound, and only
   * for an account that never signed in
   */
  public void testInvitationExpiryIsComputedFromTheEnrollmentDate() throws Exception {
    long validity = EntityBuilder.getPasswordRecoveryService().getOnboardingTokenValidity();
    long now = System.currentTimeMillis();
    Profile johnProfile = identityManager.getOrCreateUserIdentity("john").getProfile();
    johnProfile.setProperty(Profile.ENROLLMENT_DATE, String.valueOf(now - validity + 3600000L));
    identityManager.updateProfile(johnProfile);
    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(Profile.ENROLLMENT_DATE, String.valueOf(now - validity - 60000L));
    identityManager.updateProfile(maryProfile);
    Profile demoProfile = identityManager.getOrCreateUserIdentity("demo").getProfile();
    demoProfile.setProperty(Profile.ENROLLMENT_DATE, String.valueOf(now - validity - 60000L));
    demoProfile.setProperty(Profile.LAST_LOGIN_TIME, now);
    identityManager.updateProfile(demoProfile);
    try {
      startSessionAs("root", true);
      ContainerResponse response = service("GET",
                                           getURLResource("users?limit=10&offset=0&enrollmentStatus=enrolled"),
                                           "",
                                           null,
                                           null);
      assertEquals(200, response.getStatus());
      Map<String, ProfileEntity> rows = new HashMap<>();
      for (Object entity : ((CollectionEntity) response.getEntity()).getEntities()) {
        ProfileEntity row = getBaseEntity(entity, ProfileEntity.class);
        rows.put(row.getUsername(), row);
      }
      assertEquals(Boolean.FALSE, rows.get("john").getEnrollmentExpired());
      assertEquals(Boolean.TRUE, rows.get("mary").getEnrollmentExpired());
      // Signed in once: the invitation was accepted, nothing is pending
      assertNull(rows.get("demo").getEnrollmentExpired());
      assertFalse(rows.containsKey("root"));
    } finally {
      johnProfile.removeProperty(Profile.ENROLLMENT_DATE);
      identityManager.updateProfile(johnProfile);
      maryProfile.removeProperty(Profile.ENROLLMENT_DATE);
      identityManager.updateProfile(maryProfile);
      demoProfile.removeProperty(Profile.ENROLLMENT_DATE);
      demoProfile.removeProperty(Profile.LAST_LOGIN_TIME);
      identityManager.updateProfile(demoProfile);
    }
  }

  /**
   * A bulk deactivation the store swallows, as with the deactivation option
   * of the identity store off, leaves the user out of the updated ones
   */
  public void testBulkStatusChangeListsOnlyTheUsersWhoseStatusHolds() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    confirmedSessionUser = "root";
    UserHandler realHandler = organizationService.getUserHandler();
    // The test container's handler is an in-memory one: no cache to evict
    UserHandler swallowingHandler = spy(realHandler);
    doReturn(null).when(swallowingHandler).setEnabled(anyString(), anyBoolean(), anyBoolean());
    OrganizationService swallowingService = mock(OrganizationService.class);
    when(swallowingService.getUserHandler()).thenReturn(swallowingHandler);
    registerUserRestWith(passwordRecoveryService, swallowingService);

    byte[] users = "[\"john\"]".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
    listHeaders.putSingle("content-type", "application/json");
    ContainerResponse response = service("PATCH", getURLResource("users/bulk/disable"), "", listHeaders, users, "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of(), response.getEntity());
    assertTrue(realHandler.findUserByName("john", UserStatus.ANY).isEnabled());
  }

  /**
   * A store failure thrown for one user leaves that user out of the updated
   * list and the batch carries on with the next, as a failed onboard does:
   * the first user's write throws, the second is applied and listed
   */
  public void testBulkDisableLeavesOutAUserWhoseWriteThrowsAndCarriesOn() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    confirmedSessionUser = "root";
    UserHandler realHandler = organizationService.getUserHandler();
    UserHandler throwingHandler = spy(realHandler);
    doThrow(new IllegalStateException("store down")).when(throwingHandler).setEnabled(eq("john"), anyBoolean(), anyBoolean());
    OrganizationService throwingService = mock(OrganizationService.class);
    when(throwingService.getUserHandler()).thenReturn(throwingHandler);
    registerUserRestWith(passwordRecoveryService, throwingService);
    try {
      byte[] users = "[\"john\",\"mary\"]".getBytes(StandardCharsets.UTF_8);
      MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
      listHeaders.putSingle("content-type", "application/json");
      ContainerResponse response = service("PATCH", getURLResource("users/bulk/disable"), "", listHeaders, users, "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("mary"), response.getEntity());
      assertTrue(realHandler.findUserByName("john", UserStatus.ANY).isEnabled());
      assertFalse(realHandler.findUserByName("mary", UserStatus.ANY).isEnabled());
    } finally {
      realHandler.setEnabled("mary", true, false);
    }
  }

  /**
   * The mirror path: a thrown failure on a bulk enable leaves that user out
   * and the batch carries on with the next, answering 200: the first user's
   * write throws and the account stays disabled, the second is applied and
   * listed
   */
  public void testBulkEnableLeavesOutAUserWhoseWriteThrowsAndCarriesOn() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    confirmedSessionUser = "root";
    UserHandler realHandler = organizationService.getUserHandler();
    realHandler.setEnabled("john", false, false);
    realHandler.setEnabled("mary", false, false);
    UserHandler throwingHandler = spy(realHandler);
    doThrow(new IllegalStateException("store down")).when(throwingHandler).setEnabled(eq("john"), anyBoolean(), anyBoolean());
    OrganizationService throwingService = mock(OrganizationService.class);
    when(throwingService.getUserHandler()).thenReturn(throwingHandler);
    registerUserRestWith(passwordRecoveryService, throwingService);
    try {
      byte[] users = "[\"john\",\"mary\"]".getBytes(StandardCharsets.UTF_8);
      MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
      listHeaders.putSingle("content-type", "application/json");
      ContainerResponse response = service("PATCH", getURLResource("users/bulk/enable"), "", listHeaders, users, "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("mary"), response.getEntity());
      assertFalse(realHandler.findUserByName("john", UserStatus.ANY).isEnabled());
      assertTrue(realHandler.findUserByName("mary", UserStatus.ANY).isEnabled());
    } finally {
      realHandler.setEnabled("john", true, false);
      realHandler.setEnabled("mary", true, false);
    }
  }

  /**
   * The bulk read-back evicts the user's cache entry after the restart: a
   * cache still holding the attempted status would list a user the store
   * did not update
   */
  public void testBulkStatusReadBackEvictsTheCachedUser() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    confirmedSessionUser = "root";
    User stored = organizationService.getUserHandler().findUserByName("john", UserStatus.ANY);
    UserImpl attempted = new UserImpl("john");
    attempted.setEnabled(false);
    AtomicBoolean evicted = new AtomicBoolean(false);
    CacheableUserHandlerImpl cachedHandler = mock(CacheableUserHandlerImpl.class);
    when(cachedHandler.findUserByName("john", UserStatus.ENABLED)).thenReturn(stored);
    when(cachedHandler.findUserByName("john", UserStatus.ANY)).thenAnswer(invocation -> evicted.get() ? stored : attempted);
    doAnswer(invocation -> {
      evicted.set(true);
      return null;
    }).when(cachedHandler).clearCache("john");
    OrganizationService cachedService = mock(OrganizationService.class);
    when(cachedService.getUserHandler()).thenReturn(cachedHandler);
    registerUserRestWith(passwordRecoveryService, cachedService);

    byte[] users = "[\"john\"]".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> listHeaders = new MultivaluedMapImpl();
    listHeaders.putSingle("content-type", "application/json");
    ContainerResponse response = service("PATCH", getURLResource("users/bulk/disable"), "", listHeaders, users, "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of(), response.getEntity());
    assertTrue(evicted.get());
  }

  public void testFormFieldsWritesRequireAnAdministrator() throws Exception {
    startSessionAs("mary");
    assertEquals(403, getResponseAs("POST", FORM_FIELDS_VALIDATION, "[]", "mary").getStatus());
    assertEquals(403, getResponseAs("PUT", formFieldsOf("john"), "[]", "mary").getStatus());
    assertEquals(403, getResponseAs("POST", formFieldsValidationOf("john"), "[]", "mary").getStatus());
  }

  public void testFormFieldsWritesRequireAConfirmedSession() throws Exception {
    confirmationSettings.setEnabled(true);
    startSessionAs("root", true);
    assertOtpRequired(getResponseAs("POST", FORM_FIELDS_VALIDATION, "[]", "root"));
    assertOtpRequired(getResponseAs("PUT", formFieldsOf("john"), "[]", "root"));
    assertOtpRequired(getResponseAs("POST", formFieldsValidationOf("john"), "[]", "root"));

    confirmedSessionUser = "root";
    assertEquals(200, getResponseAs("POST", FORM_FIELDS_VALIDATION, "[]", "root").getStatus());
    assertEquals(204, getResponseAs("PUT", formFieldsOf("john"), "[]", "root").getStatus());
    assertEquals(200, getResponseAs("POST", formFieldsValidationOf("john"), "[]", "root").getStatus());
  }

  public void testFormFieldsRefusalsNameTheirCodeAndAttribute() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    createFormSetting("formMail", setting -> setting.setPropertyType("email"));
    createFormSetting("formCity", setting -> {
      setting.setDropdownList(true);
      setting.setPropertyOptions(List.of(new ProfilePropertyOption(null, "Paris", null)));
    });
    createFormSetting("formBadge", setting -> setting.setRequired(true));
    startSessionAs("root", true);
    String[][] refusals = {
        { "formUnknown", "x", ProfileFormFieldException.NOT_ALLOWED },
        { "formCity", "Lyon", ProfileFormFieldException.INVALID_OPTION },
        { "formBadge", " ", ProfileFormFieldException.REQUIRED },
        { "formMail", "not-an-email", ProfileFormFieldException.INVALID_EMAIL },
        { "formTeam", "a".repeat(2001), ProfileFormFieldException.TOO_LONG },
        { "formTeam", "[]", ProfileFormFieldException.INVALID_VALUE }, };
    for (String[] refusal : refusals) {
      String body = formFieldsBody(refusal[0], refusal[1]);
      assertFormFieldRefused(getResponseAs("POST", FORM_FIELDS_VALIDATION + "?complete=false", body, "root"), refusal[2], refusal[0]);
      assertFormFieldRefused(getResponseAs("PUT", formFieldsOf("john") + "?complete=false", body, "root"), refusal[2], refusal[0]);
      assertFormFieldRefused(getResponseAs("POST", formFieldsValidationOf("john"), body, "root"), refusal[2], refusal[0]);
    }
    verify(profileFormFieldService, never()).save(nullable(String.class), nullable(Map.class), nullable(String.class));
  }

  public void testFormFieldsDryRunWritesNothing() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    startSessionAs("root", true);
    assertEquals(200, getResponseAs("POST", FORM_FIELDS_VALIDATION, formFieldsBody("formTeam", "Sales"), "root").getStatus());
    verify(profileFormFieldService, never()).save(nullable(String.class), nullable(Map.class), nullable(String.class));
  }

  public void testFormFieldsAreSavedOnAnAccountADisabledOneIncluded() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    startSessionAs("root", true);
    assertEquals(204, getResponseAs("PUT", formFieldsOf("john"), formFieldsBody("formTeam", "Sales"), "root").getStatus());
    assertEquals("Sales", profileFormFieldService.getProfile("john").getProperty("formTeam"));

    Identity demo = identityManager.getOrCreateUserIdentity("demo");
    demo.setEnable(false);
    identityManager.updateIdentity(demo);
    try {
      assertEquals(200, getResponseAs("POST", formFieldsValidationOf("demo"), formFieldsBody("formTeam", "Support"), "root")
                                     .getStatus());
      assertEquals(204, getResponseAs("PUT", formFieldsOf("demo"), formFieldsBody("formTeam", "Support"), "root").getStatus());
      assertEquals("Support", profileFormFieldService.getProfile("demo").getProperty("formTeam"));
    } finally {
      demo.setEnable(true);
      identityManager.updateIdentity(demo);
    }
  }

  /**
   * A multi-valued attribute is sent as values and stored as a list of
   * values; each attribute sent in the other one's shape is refused.
   */
  public void testAMultiValuedFieldIsSentAsValuesAndSavedAsAList() throws Exception {
    createFormSetting("formSkills", setting -> setting.setMultiValued(true));
    createFormSetting("formTeam", setting -> {
    });
    startSessionAs("root", true);
    String skills = "[{\"propertyName\":\"formSkills\",\"values\":[\"Java\",\"Vue\"]}]";
    assertEquals(200, getResponseAs("POST", FORM_FIELDS_VALIDATION, skills, "root").getStatus());
    assertEquals(204, getResponseAs("PUT", formFieldsOf("john"), skills, "root").getStatus());
    Object stored = profileFormFieldService.getProfile("john").getProperty("formSkills");
    assertTrue(String.valueOf(stored), stored instanceof ArrayList);
    assertEquals(List.of(Map.of("value", "Java"), Map.of("value", "Vue")), stored);

    assertFormFieldRefused(getResponseAs("PUT",
                                         formFieldsOf("john"),
                                         "[{\"propertyName\":\"formTeam\",\"values\":[\"Sales\"]}]",
                                         "root"),
                           ProfileFormFieldException.INVALID_VALUE,
                           "formTeam");
    assertFormFieldRefused(getResponseAs("PUT", formFieldsOf("john"), formFieldsBody("formSkills", "Java"), "root"),
                           ProfileFormFieldException.INVALID_VALUE,
                           "formSkills");
  }

  public void testFormFieldsOfAUserWithNoIdentityAreNotFoundAndCreateNone() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    startSessionAs("root", true);
    assertEquals(404, getResponseAs("PUT", formFieldsOf("nobody"), formFieldsBody("formTeam", "Sales"), "root").getStatus());
    assertEquals(404,
                 getResponseAs("POST", formFieldsValidationOf("nobody"), formFieldsBody("formTeam", "Sales"), "root").getStatus());
    assertNull(getContainer().getComponentInstanceOfType(IdentityStorage.class)
                             .findIdentity(OrganizationIdentityProvider.NAME, "nobody"));

    // A user whose creation broadcast nothing has no identity yet
    String login = "formfields" + System.nanoTime();
    User user = organizationService.getUserHandler().createUserInstance(login);
    user.setFirstName("Jane");
    user.setLastName("Doe");
    user.setEmail(login + "@example.com");
    organizationService.getUserHandler().createUser(user, false);
    try {
      assertEquals(404, getResponseAs("PUT", formFieldsOf(login), formFieldsBody("formTeam", "Sales"), "root").getStatus());
      assertEquals(404,
                   getResponseAs("POST", formFieldsValidationOf(login), formFieldsBody("formTeam", "Sales"), "root").getStatus());
      assertNull(getContainer().getComponentInstanceOfType(IdentityStorage.class)
                               .findIdentity(OrganizationIdentityProvider.NAME, login));
    } finally {
      organizationService.getUserHandler().removeUser(login, false);
    }
  }

  public void testFormFieldsOfADeletedUserAreNotFound() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    String login = "formfieldsdeleted" + System.nanoTime();
    User user = organizationService.getUserHandler().createUserInstance(login);
    user.setFirstName("Jane");
    user.setLastName("Doe");
    user.setEmail(login + "@example.com");
    organizationService.getUserHandler().createUser(user, false);
    try {
      identityManager.hardDeleteIdentity(identityManager.getOrCreateUserIdentity(login));
      startSessionAs("root", true);
      assertEquals(404,
                   getResponseAs("POST", formFieldsValidationOf(login), formFieldsBody("formTeam", "Sales"), "root").getStatus());
      assertEquals(404, getResponseAs("PUT", formFieldsOf(login), formFieldsBody("formTeam", "Sales"), "root").getStatus());
    } finally {
      organizationService.getUserHandler().removeUser(login, false);
    }
  }

  /**
   * The edition's dry run checks the values sent against what the user's
   * profile holds: a legacy dropdown value already stored passes there and
   * not on creation, a Required attribute left out is not asked for, an
   * attribute sent empty is a clear, and nothing is written.
   */
  public void testTheEditionDryRunChecksAgainstTheStoredValuesAndWritesNothing() throws Exception {
    createFormSetting("formTeam", setting -> {
    });
    createFormSetting("formCity", setting -> {
      setting.setDropdownList(true);
      setting.setPropertyOptions(List.of(new ProfilePropertyOption(null, "Paris", null)));
    });
    createFormSetting("formBadge", setting -> setting.setRequired(true));
    // A user of its own: the legacy value it stores would pass the other
    // tests' edition refusals on a shared user
    String login = "formfieldsedit" + System.nanoTime();
    User user = organizationService.getUserHandler().createUserInstance(login);
    user.setFirstName("Jane");
    user.setLastName("Doe");
    user.setEmail(login + "@example.com");
    organizationService.getUserHandler().createUser(user, false);
    Identity identity = identityManager.getOrCreateUserIdentity(login);
    try {
      Profile profile = identity.getProfile();
      profile.setProperty("formTeam", "Sales");
      profile.setProperty("formCity", "Lyon");
      identityManager.updateProfile(profile);
      startSessionAs("root", true);

      String legacy = formFieldsBody("formCity", "Lyon");
      assertEquals(200, getResponseAs("POST", formFieldsValidationOf(login), legacy, "root").getStatus());
      assertFormFieldRefused(getResponseAs("POST", FORM_FIELDS_VALIDATION + "?complete=false", legacy, "root"),
                             ProfileFormFieldException.INVALID_OPTION,
                             "formCity");

      String changeAndClear = "[{\"propertyName\":\"formTeam\",\"value\":\"Support\"},"
          + "{\"propertyName\":\"formCity\",\"value\":\"\"}]";
      assertEquals(200, getResponseAs("POST", formFieldsValidationOf(login), changeAndClear, "root").getStatus());
      Profile stored = profileFormFieldService.getProfile(login);
      assertEquals("Sales", stored.getProperty("formTeam"));
      assertEquals("Lyon", stored.getProperty("formCity"));
      verify(profileFormFieldService, never()).save(nullable(String.class), nullable(Map.class), nullable(String.class));
    } finally {
      identityManager.hardDeleteIdentity(identity);
      organizationService.getUserHandler().removeUser(login, false);
    }
  }

  /**
   * On an account just created, an optional attribute sent empty is ignored,
   * so it leaves the attribute's value and the memberships a
   * group-synchronized one grants; on edition it clears it.
   */
  public void testAnEmptyOptionalFieldClearsOnEditionOnly() throws Exception {
    createFormSetting("formSync", setting -> setting.setGroupSynchronized(true));
    startSessionAs("root", true);
    assertEquals(204, getResponseAs("PUT", formFieldsOf("john") + "?complete=false", formFieldsBody("formSync", "before"), "root")
                                   .getStatus());

    assertEquals(204, getResponseAs("PUT", formFieldsOf("john"), formFieldsBody("formSync", ""), "root").getStatus());
    assertEquals("before", profileFormFieldService.getProfile("john").getProperty("formSync"));

    assertEquals(204, getResponseAs("PUT", formFieldsOf("john") + "?complete=false", formFieldsBody("formSync", ""), "root")
                                   .getStatus());
    assertEquals("", profileFormFieldService.getProfile("john").getProperty("formSync"));
  }

  public void testANonEditableAttributeIsRefusedToAnAdministrator() throws Exception {
    createFormSetting("formLocked", setting -> setting.setEditable(false));
    startSessionAs("root", true);
    assertFormFieldRefused(getResponseAs("PUT", formFieldsOf("john"), formFieldsBody("formLocked", "x"), "root"),
                           ProfileFormFieldException.NOT_ALLOWED,
                           "formLocked");
  }

  /**
   * A listed attribute another node created, which this node's cached settings
   * list lacks, is in the account form's list, read from the store, and has no
   * entry in the user's settings, read from the cached list.
   */
  public void testAnAttributeOnlyTheStoreHoldsIsListedButNotInTheUserSettings() throws Exception {
    profilePropertyService.getPropertySettings();
    ProfilePropertySetting setting = newFormSetting("formStoreOnly");
    ProfileSettingStorage storeOnly = new ProfileSettingStorage(getContainer().getComponentInstanceOfType(ProfilePropertySettingDAO.class),
                                                                getContainer().getComponentInstanceOfType(ProfilePropertyOptionDAO.class));
    tearDownProfilePropertyList.add(storeOnly.saveProfilePropertySetting(setting, true));
    restartTransaction();
    startSessionAs("root");

    ProfileEntity john = getBaseEntity(service("GET", getURLResource("users/john?expand=settings"), "", null, null).getEntity(),
                                       ProfileEntity.class);
    assertTrue(john.getProperties().stream().noneMatch(property -> "formStoreOnly".equals(property.getPropertyName())));
    assertTrue(profileFormFieldService.getSettings(ProfileFormKind.ACCOUNT)
                                      .stream()
                                      .anyMatch(listed -> "formStoreOnly".equals(listed.getPropertyName())));
  }

  private void registerUserRestWith(PasswordRecoveryService recoveryService) throws Exception {
    registerUserRestWith(recoveryService, organizationService);
  }

  private void registerUserRestWith(PasswordRecoveryService recoveryService, OrganizationService orgService) throws Exception {
    registerUserRestWith(recoveryService, orgService, identityManager);
  }

  private void registerUserRestWith(PasswordRecoveryService recoveryService,
                                    OrganizationService orgService,
                                    IdentityManager identities) throws Exception {
    removeResource(UserRest.class);
    registry(new UserRest(userACL,
                          orgService,
                          identities,
                          relationshipManager,
                          userStateService,
                          spaceService,
                          uploadService,
                          userExportService,
                          userImportService,
                          imageThumbnailService,
                          profilePropertyServiceSpy,
                          recoveryService,
                          localeConfigService,
                          settingService,
                          otpService,
                          accountKindService,
                          profileFormFieldService,
                          cookieTokenService,
                          remindPasswordTokenService,
                          onboardingTokenService));
  }

  /**
   * Changes the email of the account stored as john through both endpoints,
   * signed in and asking as "John", over a store that answers that spelling
   * with the stored account. The addresses carry the tag of the test: a
   * change commits, and an address the account already holds is refused under
   * another spelling of its login.
   */
  private void changeEmailOfJohnSpelledWithACapital(String tag) throws Exception {
    registerUserRestAnswering("John", "john");
    startSessionAs("John");
    try (MockedStatic<RestUtils> restUtils = mockStatic(RestUtils.class, CALLS_REAL_METHODS)) {
      restUtils.when(() -> RestUtils.getUserIdentity("John"))
               .thenAnswer(invocation -> identityManager.getOrCreateUserIdentity("john"));
      changeEmailOnBothEndpoints("John", "john." + tag + ".new@platform.com", "john." + tag + ".other@platform.com");
    }
  }

  /**
   * Registers the endpoints over an organization and an identity manager that
   * answer a login under another spelling than the stored one with the account
   * stored under the stored login, as the stores that compare logins ignoring
   * their case do (the test database compares them exactly), or that store no
   * account under the login asked.
   *
   * @param askedLogin the login the organization is asked for
   * @param storedLogin the login of the account the organization answers with,
   *          or null when it stores no account under the login asked
   */
  private void registerUserRestAnswering(String askedLogin, String storedLogin) throws Exception {
    UserHandler realHandler = organizationService.getUserHandler();
    UserHandler answeringHandler = spy(realHandler);
    User storedUser = storedLogin == null ? null : realHandler.findUserByName(storedLogin, UserStatus.ANY);
    doReturn(storedUser).when(answeringHandler).findUserByName(eq(askedLogin), any(UserStatus.class));
    OrganizationService answeringService = mock(OrganizationService.class);
    when(answeringService.getUserHandler()).thenReturn(answeringHandler);
    IdentityManager answeringIdentityManager = spy(identityManager);
    if (storedLogin != null) {
      doAnswer(invocation -> identityManager.getOrCreateUserIdentity(storedLogin)).when(answeringIdentityManager)
                                                                                 .getOrCreateUserIdentity(askedLogin);
    }
    registerUserRestWith(passwordRecoveryService, answeringService, answeringIdentityManager);
  }

  private void createFormSetting(String name, Consumer<ProfilePropertySetting> configurer) throws Exception {
    ProfilePropertySetting setting = newFormSetting(name);
    configurer.accept(setting);
    tearDownProfilePropertyList.add(profilePropertyService.createPropertySetting(setting));
  }

  private ProfilePropertySetting newFormSetting(String name) {
    ProfilePropertySetting setting = new ProfilePropertySetting();
    setting.setPropertyName(name);
    setting.setPropertyType("text");
    setting.setActive(true);
    setting.setEditable(true);
    setting.setVisible(true);
    setting.setOrder(0L);
    setting.setListedOnAccountForm(true);
    return setting;
  }

  private String formFieldsOf(String username) {
    return "/v1/social/users/" + username + "/form-fields";
  }

  private String formFieldsValidationOf(String username) {
    return formFieldsOf(username) + "/validate";
  }

  private String formFieldsBody(String propertyName, String value) {
    return "[{\"propertyName\":\"" + propertyName + "\",\"value\":\"" + value + "\"}]";
  }

  private void assertFormFieldRefused(ContainerResponse response, String code, String propertyName) {
    assertEquals(String.valueOf(response.getEntity()), 400, response.getStatus());
    ProfileFormFieldErrorEntity error = (ProfileFormFieldErrorEntity) response.getEntity();
    assertEquals(code, error.getCode());
    assertEquals(propertyName, error.getPropertyName());
  }

  /**
   * Saving a parent property refuses a change of its non-editable sub-field
   * and keeps the stored entries, while a save that keeps them unchanged
   * stores the editable sub-fields, and an administrator changes both
   */
  public void testNonEditableSubFieldIsKeptWhenItsParentIsSaved() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName(CONTACT_LINES);
    parent.setPropertyType("text");
    parent.setMultiValued(true);
    parent.setEditable(true);
    parent.setActive(true);
    parent = profilePropertyService.createPropertySetting(parent);
    tearDownProfilePropertyList.add(parent);
    ProfilePropertySetting lockedChild = createChildSetting(parent, "locked-line", false);
    ProfilePropertySetting freeChild = createChildSetting(parent, "free-line", true);
    // Children first: their parent is deleted last
    tearDownProfilePropertyList.add(0, lockedChild);
    tearDownProfilePropertyList.add(0, freeChild);

    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(CONTACT_LINES,
                            new ArrayList<>(List.of(Map.of("key", "locked-line", "value", "stored-locked"),
                                                    Map.of("key", "free-line", "value", "stored-free"))));
    identityManager.updateProfile(maryProfile);

    startSessionAs("mary");
    ContainerResponse response = getResponseAs("PATCH",
                                               "/v1/social/users/mary/profile/properties",
                                               contactLinesInput(parent, "changed-locked", "stored-free"),
                                               "mary");
    assertEquals(401, response.getStatus());
    assertEquals(List.of("stored-locked"), getContactLines("mary", "locked-line"));
    assertEquals(List.of("stored-free"), getContactLines("mary", "free-line"));

    response = getResponseAs("PATCH",
                             "/v1/social/users/mary/profile/properties",
                             contactLinesInput(parent, "stored-locked", "changed-free"),
                             "mary");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of("stored-locked"), getContactLines("mary", "locked-line"));
    assertEquals(List.of("changed-free"), getContactLines("mary", "free-line"));

    startSessionAs("root", true);
    response = getResponseAs("PATCH",
                             "/v1/social/users/mary/profile/properties",
                             contactLinesInput(parent, "admin-locked", "changed-free"),
                             "root");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of("admin-locked"), getContactLines("mary", "locked-line"));
  }

  /**
   * The profile entity endpoint rebuilds the URLs it receives as entries that
   * name no sub-field: saving them would empty a non-editable sub-field of the
   * URLs, even with its stored link sent back as it is, so the save is
   * refused and the stored entries are kept. The URLs and the experiences are
   * the only parents this endpoint can write a list to: its reader maps a
   * body key only when the entity has a setter of that name
   */
  @SuppressWarnings("unchecked")
  public void testNonEditableSubFieldIsKeptWhenItsParentIsSavedAsAProfileEntity() throws Exception {
    ProfilePropertySetting urls = getStoredSetting(Profile.CONTACT_URLS);
    tearDownProfilePropertyList.add(0, createChildSetting(urls, "locked-url", false));

    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(Profile.CONTACT_URLS,
                            new ArrayList<>(List.of(Map.of("key", "locked-url", "value", "https://stored.example"))));
    identityManager.updateProfile(maryProfile);
    try {
      startSessionAs("mary");
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile",
                                                 "{\"" + ProfileEntity.URLS + "\":[{\"url\":\"https://stored.example\"}]}",
                                                 "mary");
      assertEquals(String.valueOf(response.getEntity()), 401, response.getStatus());
      Object storedUrls = identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.CONTACT_URLS);
      assertEquals(List.of(Map.of("key", "locked-url", "value", "https://stored.example")),
                   ((List<Map<String, String>>) storedUrls).stream().map(HashMap::new).toList());
    } finally {
      // The storage writes the URLs as a list: an empty one clears them
      maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      maryProfile.setProperty(Profile.CONTACT_URLS, new ArrayList<>());
      identityManager.updateProfile(maryProfile);
    }
  }

  /**
   * A non-editable sub-field whose setting name carries its parent's name is
   * also kept when its stored entries name it without the parent's name: a
   * change under either name is refused, and a save under the full name, as
   * the profile screen sends it, that keeps the value is stored
   */
  public void testNonEditableSubFieldIsKeptUnderItsShortKey() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName(CONTACT_LINES);
    parent.setPropertyType("text");
    parent.setMultiValued(true);
    parent.setEditable(true);
    parent.setActive(true);
    parent = profilePropertyService.createPropertySetting(parent);
    tearDownProfilePropertyList.add(parent);
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "contact-lines.locked-line", false));

    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(CONTACT_LINES,
                            new ArrayList<>(List.of(Map.of("key", "locked-line", "value", "stored-locked"))));
    identityManager.updateProfile(maryProfile);

    startSessionAs("mary");
    ContainerResponse response = getResponseAs("PATCH",
                                               "/v1/social/users/mary/profile/properties",
                                               "[{\"id\":" + parent.getId()
                                                   + ",\"propertyName\":\"contact-lines\",\"multiValued\":true,\"children\":["
                                                   + "{\"propertyName\":\"locked-line\",\"value\":\"changed-locked\"}]}]",
                                               "mary");
    assertEquals(401, response.getStatus());
    assertEquals(List.of("stored-locked"), getContactLines("mary", "locked-line"));

    response = getResponseAs("PATCH",
                             "/v1/social/users/mary/profile/properties",
                             fullKeyInput(parent, "changed-locked"),
                             "mary");
    assertEquals(401, response.getStatus());
    assertEquals(List.of("stored-locked"), getContactLines("mary", "locked-line"));

    response = getResponseAs("PATCH",
                             "/v1/social/users/mary/profile/properties",
                             fullKeyInput(parent, "stored-locked"),
                             "mary");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of("stored-locked"), getContactLines("mary", "contact-lines.locked-line"));
  }

  /**
   * A text written to a parent property that the storage reads back as
   * entries is refused when the parent has a non-editable sub-field, and
   * nothing is stored, while an ordinary text is stored, and such a text on
   * a parent whose sub-fields are all editable is accepted
   */
  public void testNonEditableSubFieldIsNotFilledThroughItsParentText() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName(CONTACT_LINES);
    parent.setPropertyType("text");
    parent.setMultiValued(true);
    parent.setEditable(true);
    parent.setActive(true);
    parent = profilePropertyService.createPropertySetting(parent);
    tearDownProfilePropertyList.add(parent);
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "locked-line", false));

    startSessionAs("mary");
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    String entries = URLEncoder.encode("[{\"key\":\"locked-line\",\"value\":\"filled\"}]", StandardCharsets.UTF_8);
    ContainerResponse response = service("PATCH",
                                         getURLResource("users/mary"),
                                         "",
                                         headers,
                                         ("name=" + CONTACT_LINES + "&value=" + entries).getBytes(),
                                         "mary");
    assertEquals(401, response.getStatus());
    Identity mary = identityManager.getOrCreateUserIdentity("mary");
    assertNull(identityManager.getIdentity(mary.getId()).getProfile().getProperty(CONTACT_LINES));

    response = service("PATCH",
                       getURLResource("users/mary"),
                       "",
                       headers,
                       ("name=" + CONTACT_LINES + "&value=plain").getBytes(),
                       "mary");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    assertEquals("plain", identityManager.getIdentity(mary.getId()).getProfile().getProperty(CONTACT_LINES));

    ProfilePropertySetting openParent = new ProfilePropertySetting();
    openParent.setPropertyName("contact-notes");
    openParent.setPropertyType("text");
    openParent.setMultiValued(true);
    openParent.setEditable(true);
    openParent.setActive(true);
    openParent = profilePropertyService.createPropertySetting(openParent);
    tearDownProfilePropertyList.add(openParent);
    tearDownProfilePropertyList.add(0, createChildSetting(openParent, "note-line", true));
    try {
      String openEntries = URLEncoder.encode("[{\"key\":\"note-line\",\"value\":\"noted\"}]", StandardCharsets.UTF_8);
      response = service("PATCH",
                         getURLResource("users/mary"),
                         "",
                         headers,
                         ("name=contact-notes&value=" + openEntries).getBytes(),
                         "mary");
      assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
    } finally {
      Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      maryProfile.removeProperty("contact-notes");
      identityManager.updateProfile(maryProfile);
    }
  }

  /**
   * A non-editable sub-field shown from its own property, as a directory
   * synchronization stores it, keeps its parent savable when the save echoes
   * or omits it, and is refused when the save changes it
   */
  public void testNonEditableSubFieldShownFromItsOwnPropertyKeepsTheParentSavable() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName(CONTACT_LINES);
    parent.setPropertyType("text");
    parent.setMultiValued(true);
    parent.setEditable(true);
    parent.setActive(true);
    parent = profilePropertyService.createPropertySetting(parent);
    tearDownProfilePropertyList.add(parent);
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "contact-lines.locked-line", false));
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "free-line", true));

    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty("contact-lines.locked-line", "synced");
    identityManager.updateProfile(maryProfile);
    try {
      startSessionAs("mary");
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile/properties",
                                                 contactLinesInput(parent, "contact-lines.locked-line", "synced", "first-free"),
                                                 "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("first-free"), getContactLines("mary", "free-line"));

      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               "[{\"id\":" + parent.getId()
                                   + ",\"propertyName\":\"contact-lines\",\"multiValued\":true,\"children\":["
                                   + "{\"propertyName\":\"free-line\",\"value\":\"second-free\"}]}]",
                               "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of("second-free"), getContactLines("mary", "free-line"));

      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               contactLinesInput(parent, "contact-lines.locked-line", "changed-locked", "second-free"),
                               "mary");
      assertEquals(401, response.getStatus());
      assertEquals(List.of(), getContactLines("mary", "contact-lines.locked-line"));
    } finally {
      maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      maryProfile.removeProperty("contact-lines.locked-line");
      identityManager.updateProfile(maryProfile);
    }
  }

  /**
   * A blank stored entry of a non-editable sub-field, which a save drops, does
   * not refuse the save of its parent's editable sub-fields
   */
  public void testBlankNonEditableSubFieldEntryKeepsTheParentSavable() throws Exception {
    ProfilePropertySetting parent = new ProfilePropertySetting();
    parent.setPropertyName(CONTACT_LINES);
    parent.setPropertyType("text");
    parent.setMultiValued(true);
    parent.setEditable(true);
    parent.setActive(true);
    parent = profilePropertyService.createPropertySetting(parent);
    tearDownProfilePropertyList.add(parent);
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "locked-line", false));
    tearDownProfilePropertyList.add(0, createChildSetting(parent, "free-line", true));

    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(CONTACT_LINES,
                            new ArrayList<>(List.of(Map.of("key", "locked-line", "value", " "),
                                                    Map.of("key", "free-line", "value", "stored-free"))));
    identityManager.updateProfile(maryProfile);

    startSessionAs("mary");
    ContainerResponse response = getResponseAs("PATCH",
                                               "/v1/social/users/mary/profile/properties",
                                               "[{\"id\":" + parent.getId()
                                                   + ",\"propertyName\":\"contact-lines\",\"multiValued\":true,\"children\":["
                                                   + "{\"propertyName\":\"free-line\",\"value\":\"changed-free\"}]}]",
                                               "mary");
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    assertEquals(List.of("changed-free"), getContactLines("mary", "free-line"));
  }

  /**
   * The banner reset removes the banner only: on another field it is an
   * ordinary write, refused on a non-editable field and on the external
   * marker, which both keep their value
   */
  public void testBannerResetRemovesNoOtherField() throws Exception {
    ProfilePropertySetting department = getStoredSetting(Profile.DEPARTMENT);
    boolean departmentEditable = department.isEditable();
    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    maryProfile.setProperty(Profile.EXTERNAL, "true");
    maryProfile.setProperty(Profile.DEPARTMENT, "Sales");
    identityManager.updateProfile(maryProfile);
    try {
      setEditable(department, false);
      startSessionAs("mary");
      MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
      headers.putSingle("Content-Type", "application/x-www-form-urlencoded");

      ContainerResponse response = service("PATCH",
                                           getURLResource("users/mary"),
                                           "",
                                           headers,
                                           ("name=" + Profile.EXTERNAL + "&value=DEFAULT_BANNER").getBytes(),
                                           "mary");
      assertEquals(401, response.getStatus());
      assertEquals("true", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.EXTERNAL));
      assertTrue(identityManager.getOrCreateUserIdentity("mary").isExternal());

      response = service("PATCH",
                         getURLResource("users/mary"),
                         "",
                         headers,
                         ("name=" + Profile.DEPARTMENT + "&value=DEFAULT_BANNER").getBytes(),
                         "mary");
      assertEquals(401, response.getStatus());
      assertEquals("Sales", identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(Profile.DEPARTMENT));
    } finally {
      setEditable(getStoredSetting(Profile.DEPARTMENT), departmentEditable);
      maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
      maryProfile.removeProperty(Profile.EXTERNAL);
      maryProfile.removeProperty(Profile.DEPARTMENT);
      identityManager.updateProfile(maryProfile);
    }
  }

  /**
   * The banner reset is refused to its owner when the banner is not editable,
   * and an administrator still resets it
   */
  public void testBannerResetFollowsTheBannerEditableSetting() throws Exception {
    ProfilePropertySetting banner = new ProfilePropertySetting();
    banner.setPropertyName(Profile.BANNER);
    banner.setPropertyType("text");
    banner.setEditable(false);
    banner.setActive(true);
    tearDownProfilePropertyList.add(profilePropertyService.createPropertySetting(banner));
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("Content-Type", "application/x-www-form-urlencoded");
    byte[] reset = ("name=" + Profile.BANNER + "&value=DEFAULT_BANNER").getBytes();

    startSessionAs("mary");
    ContainerResponse response = service("PATCH", getURLResource("users/mary"), "", headers, reset, "mary");
    assertEquals(401, response.getStatus());

    startSessionAs("root", true);
    response = service("PATCH", getURLResource("users/mary"), "", headers, reset, "root");
    assertEquals(String.valueOf(response.getEntity()), 204, response.getStatus());
  }

  /**
   * The account update refuses a change of a non-editable first or last name
   * and keeps the stored one, stores a request that keeps it unchanged or
   * omits it, and stores an administrator's change
   */
  public void testAccountUpdateKeepsNonEditableNames() throws Exception {
    ProfilePropertySetting firstName = getStoredSetting(Profile.FIRST_NAME);
    ProfilePropertySetting lastName = getStoredSetting(Profile.LAST_NAME);
    boolean firstNameEditable = firstName.isEditable();
    boolean lastNameEditable = lastName.isEditable();
    User mary = organizationService.getUserHandler().findUserByName("mary");
    String storedFirstName = mary.getFirstName();
    String storedLastName = mary.getLastName();
    String rootFirstName = organizationService.getUserHandler().findUserByName("root").getFirstName();
    try {
      setEditable(firstName, false);
      startSessionAs("mary");
      ContainerResponse response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Changed\"}", "mary");
      assertEquals(401, response.getStatus());
      assertEquals(storedFirstName, organizationService.getUserHandler().findUserByName("mary").getFirstName());

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"lastname\":\"Without first name\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(storedFirstName, organizationService.getUserHandler().findUserByName("mary").getFirstName());
      assertEquals("Without first name", organizationService.getUserHandler().findUserByName("mary").getLastName());

      response = getResponseAs("PUT",
                               "/v1/social/users/mary",
                               "{\"firstname\":\"" + storedFirstName + "\",\"lastname\":\"Changed\"}",
                               "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(storedFirstName, organizationService.getUserHandler().findUserByName("mary").getFirstName());
      assertEquals("Changed", organizationService.getUserHandler().findUserByName("mary").getLastName());

      setEditable(getStoredSetting(Profile.LAST_NAME), false);
      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"lastname\":\"Changed again\"}", "mary");
      assertEquals(401, response.getStatus());
      assertEquals("Changed", organizationService.getUserHandler().findUserByName("mary").getLastName());

      startSessionAs("root", true);
      response = getResponseAs("PUT", "/v1/social/users/root", "{\"firstname\":\"Administrator\"}", "root");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals("Administrator", organizationService.getUserHandler().findUserByName("root").getFirstName());
    } finally {
      setEditable(getStoredSetting(Profile.FIRST_NAME), firstNameEditable);
      setEditable(getStoredSetting(Profile.LAST_NAME), lastNameEditable);
      User user = organizationService.getUserHandler().findUserByName("mary");
      user.setFirstName(storedFirstName);
      user.setLastName(storedLastName);
      organizationService.getUserHandler().saveUser(user, true);
      User root = organizationService.getUserHandler().findUserByName("root");
      root.setFirstName(rootFirstName);
      organizationService.getUserHandler().saveUser(root, true);
    }
  }

  /**
   * The account update applies to the first and last names it stores the
   * rule the other name writes apply: a name outside it is refused with 400
   * before anything is written, markup included, a refusal of one name
   * keeps the other unwritten, and a name the update ignores, null or empty,
   * or that it receives as stored, is not checked: an account whose stored name
   * is outside the rule stays editable until that name changes
   */
  public void testAccountUpdateAppliesTheNameRule() throws Exception {
    User mary = organizationService.getUserHandler().findUserByName("mary");
    String storedFirstName = mary.getFirstName();
    String storedLastName = mary.getLastName();
    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    Object profileFirstName = maryProfile.getProperty(Profile.FIRST_NAME);
    Object profileLastName = maryProfile.getProperty(Profile.LAST_NAME);
    try {
      startSessionAs("mary");
      ContainerResponse response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"<b>x</b>\"}", "mary");
      assertEquals(400, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).startsWith("FIRSTNAME:"));
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"lastname\":\"<i>y</i>\"}", "mary");
      assertEquals(400, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).startsWith("LASTNAME:"));
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Marie\",\"lastname\":\"<i>y</i>\"}", "mary");
      assertEquals(400, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).startsWith("LASTNAME:"));
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"   \"}", "mary");
      assertEquals(400, response.getStatus());
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"\",\"lastname\":\"Smith-O'Neil\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertMaryNames(storedFirstName, "Smith-O'Neil", storedFirstName, "Smith-O'Neil");

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Marie Claire\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertMaryNames("Marie Claire", "Smith-O'Neil", "Marie Claire", "Smith-O'Neil");

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Anna\",\"lastname\":\"\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertMaryNames("Anna", "Smith-O'Neil", "Anna", "Smith-O'Neil");

      // names stored outside the rule, as an account created before it holds them
      storeMaryNames("R2D2 stored", "L4 stored");
      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"R2D2 stored\",\"lastname\":\"Jones\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertMaryNames("R2D2 stored", "Jones", "R2D2 stored", "Jones");

      storeMaryNames("R2D2 stored", "L4 stored");
      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Anna\",\"lastname\":\"L4 stored\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertMaryNames("Anna", "L4 stored", "Anna", "L4 stored");

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"R2D2 changed\"}", "mary");
      assertEquals(400, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).startsWith("FIRSTNAME:"));
      assertMaryNames("Anna", "L4 stored", "Anna", "L4 stored");

      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"Anna\",\"lastname\":\"L4 changed\"}", "mary");
      assertEquals(400, response.getStatus());
      assertTrue(String.valueOf(response.getEntity()), String.valueOf(response.getEntity()).startsWith("LASTNAME:"));
      assertMaryNames("Anna", "L4 stored", "Anna", "L4 stored");
    } finally {
      storeMaryNames(storedFirstName, storedLastName);
    }
  }

  /**
   * A name outside the rule sent to a first or last name the administrator made
   * non-editable is answered 401, as any change of it, and not 400: the name
   * rule is checked after the non-editable settings
   */
  public void testAccountUpdateAnswers401BeforeTheNameRule() throws Exception {
    ProfilePropertySetting firstName = getStoredSetting(Profile.FIRST_NAME);
    ProfilePropertySetting lastName = getStoredSetting(Profile.LAST_NAME);
    boolean firstNameEditable = firstName.isEditable();
    boolean lastNameEditable = lastName.isEditable();
    User mary = organizationService.getUserHandler().findUserByName("mary");
    String storedFirstName = mary.getFirstName();
    String storedLastName = mary.getLastName();
    Profile maryProfile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    Object profileFirstName = maryProfile.getProperty(Profile.FIRST_NAME);
    Object profileLastName = maryProfile.getProperty(Profile.LAST_NAME);
    try {
      startSessionAs("mary");
      setEditable(firstName, false);
      ContainerResponse response = getResponseAs("PUT", "/v1/social/users/mary", "{\"firstname\":\"<b>x</b>\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 401, response.getStatus());
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);

      setEditable(getStoredSetting(Profile.FIRST_NAME), true);
      setEditable(getStoredSetting(Profile.LAST_NAME), false);
      response = getResponseAs("PUT", "/v1/social/users/mary", "{\"lastname\":\"<i>y</i>\"}", "mary");
      assertEquals(String.valueOf(response.getEntity()), 401, response.getStatus());
      assertMaryNames(storedFirstName, storedLastName, profileFirstName, profileLastName);
    } finally {
      setEditable(getStoredSetting(Profile.FIRST_NAME), firstNameEditable);
      setEditable(getStoredSetting(Profile.LAST_NAME), lastNameEditable);
      storeMaryNames(storedFirstName, storedLastName);
    }
  }

  private void storeMaryNames(String firstName, String lastName) throws Exception {
    User user = organizationService.getUserHandler().findUserByName("mary");
    user.setFirstName(firstName);
    user.setLastName(lastName);
    organizationService.getUserHandler().saveUser(user, true);
  }

  private void assertMaryNames(String userFirstName,
                               String userLastName,
                               Object profileFirstName,
                               Object profileLastName) throws Exception {
    User user = organizationService.getUserHandler().findUserByName("mary");
    assertEquals(userFirstName, user.getFirstName());
    assertEquals(userLastName, user.getLastName());
    Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    assertEquals(profileFirstName, profile.getProperty(Profile.FIRST_NAME));
    assertEquals(profileLastName, profile.getProperty(Profile.LAST_NAME));
  }

  /** SOC_IDENTITY_PROPERTIES.VALUE holds 2000 characters */
  private static final int STORED_LIMIT = 2000;

  public void testSingleValueBoundIsTheColumnLength() throws Exception {
    startSessionAs("mary");
    try {
      String limit = "a".repeat(STORED_LIMIT);
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile/properties",
                                                 singleValueInput("bounded-single", limit),
                                                 "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(limit, getStoredProperty("bounded-single"));

      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               singleValueInput("bounded-single", limit + "a"),
                               "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-single:TOO_LONG", response.getEntity());
      assertEquals(limit, getStoredProperty("bounded-single"));
    } finally {
      removeMaryProperties("bounded-single");
    }
  }

  public void testListBoundIsTheSerialisedLengthNotTheEntriesLength() throws Exception {
    startSessionAs("mary");
    try {
      // org.json writes U+20AC as a 6 characters escape (U+2028 would be blank): the list below is 331
      // characters long and 2000 once stored, as [{"value":"…"}]
      String escapeHeavy = "\u20ac".repeat(331);
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile/properties",
                                                 listInput("bounded-list", escapeHeavy),
                                                 "mary");
      assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
      assertEquals(List.of(escapeHeavy), getStoredList("bounded-list"));

      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               listInput("bounded-list", escapeHeavy + "a"),
                               "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-list:TOO_LONG", response.getEntity());
      assertEquals(List.of(escapeHeavy), getStoredList("bounded-list"));

      // Entries that are short together, but whose serialised form is not
      String half = "\u20ac".repeat(200);
      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               listInput("bounded-list", half, half),
                               "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-list:TOO_LONG", response.getEntity());
      assertEquals(List.of(escapeHeavy), getStoredList("bounded-list"));
    } finally {
      removeMaryProperties("bounded-list");
    }
  }

  public void testValueWithNulIsRefused() throws Exception {
    startSessionAs("mary");
    try {
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile/properties",
                                                 singleValueInput("bounded-single", "a" + (char) 0 + "b"),
                                                 "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-single:INVALID_VALUE", response.getEntity());
      assertNull(getStoredProperty("bounded-single"));

      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               listInput("bounded-list", "a" + (char) 0),
                               "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-list:INVALID_VALUE", response.getEntity());
      assertNull(identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty("bounded-list"));

      JSONObject keyedChild = new JSONObject().put("propertyName", "subField").put("value", "a" + (char) 0);
      response = getResponseAs("PATCH",
                               "/v1/social/users/mary/profile/properties",
                               new JSONArray().put(new JSONObject().put("propertyName", "bounded-list")
                                                                   .put("children", new JSONArray().put(keyedChild)))
                                              .toString(),
                               "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-list:INVALID_VALUE", response.getEntity());
      assertNull(getStoredProperty("bounded-list"));
    } finally {
      removeMaryProperties("bounded-single", "bounded-list");
    }
  }

  public void testNothingIsWrittenWhenOneValueOfTheRequestIsRefused() throws Exception {
    startSessionAs("mary");
    ProfilePropertySetting setting = new ProfilePropertySetting();
    setting.setPropertyName("bounded-single");
    setting.setPropertyType("text");
    setting.setMultiValued(false);
    setting.setEditable(true);
    setting.setActive(true);
    setting.setHiddenbale(true);
    setting = profilePropertyService.createPropertySetting(setting);
    tearDownProfilePropertyList.add(setting);
    long maryIdentityId = Long.parseLong(identityManager.getOrCreateUserIdentity("mary").getId());
    List<Long> hiddenBefore = new ArrayList<>(profilePropertyService.getHiddenProfilePropertyIds(maryIdentityId));
    assertFalse(hiddenBefore.contains(setting.getId()));
    try {
      JSONArray body = new JSONArray();
      body.put(new JSONObject().put("id", setting.getId())
                               .put("propertyName", "bounded-single")
                               .put("value", "fits")
                               .put("toHide", true));
      body.put(new JSONObject().put("propertyName", "bounded-other").put("value", "a".repeat(STORED_LIMIT + 1)));
      ContainerResponse response = getResponseAs("PATCH",
                                                 "/v1/social/users/mary/profile/properties",
                                                 body.toString(),
                                                 "mary");
      assertEquals(400, response.getStatus());
      assertEquals("bounded-other:TOO_LONG", response.getEntity());
      assertNull(getStoredProperty("bounded-single"));
      assertNull(getStoredProperty("bounded-other"));
      assertEquals(hiddenBefore, profilePropertyService.getHiddenProfilePropertyIds(maryIdentityId));
    } finally {
      profilePropertyService.showPropertySetting(maryIdentityId, setting.getId());
      removeMaryProperties("bounded-single", "bounded-other");
    }
  }

  private String singleValueInput(String name, String value) {
    return new JSONArray(List.of(new JSONObject().put("propertyName", name).put("value", value))).toString();
  }

  private String listInput(String name, String... values) {
    JSONArray children = new JSONArray();
    for (String value : values) {
      children.put(new JSONObject().put("value", value));
    }
    return new JSONArray(List.of(new JSONObject().put("propertyName", name)
                                                 .put("multiValued", true)
                                                 .put("children", children))).toString();
  }

  private Object getStoredProperty(String name) {
    return identityManager.getOrCreateUserIdentity("mary").getProfile().getProperty(name);
  }

  @SuppressWarnings("unchecked")
  private List<String> getStoredList(String name) {
    return ((List<Map<String, String>>) getStoredProperty(name)).stream().map(entry -> entry.get("value")).toList();
  }

  private void removeMaryProperties(String... names) {
    Profile profile = identityManager.getOrCreateUserIdentity("mary").getProfile();
    for (String name : names) {
      profile.removeProperty(name);
    }
    identityManager.updateProfile(profile);
  }

  private ProfilePropertySetting createChildSetting(ProfilePropertySetting parent,
                                                    String name,
                                                    boolean editable) throws ObjectAlreadyExistsException {
    ProfilePropertySetting child = new ProfilePropertySetting();
    child.setPropertyName(name);
    child.setPropertyType("text");
    child.setMultiValued(false);
    child.setEditable(editable);
    child.setActive(true);
    child.setParentId(parent.getId());
    return profilePropertyService.createPropertySetting(child);
  }

  private String contactLinesInput(ProfilePropertySetting parent, String lockedValue, String freeValue) {
    return contactLinesInput(parent, "locked-line", lockedValue, freeValue);
  }

  private String contactLinesInput(ProfilePropertySetting parent, String lockedKey, String lockedValue, String freeValue) {
    return "[{\"id\":" + parent.getId() + ",\"propertyName\":\"contact-lines\",\"multiValued\":true,\"children\":["
        + "{\"propertyName\":\"" + lockedKey + "\",\"value\":\"" + lockedValue + "\"},"
        + "{\"propertyName\":\"free-line\",\"value\":\"" + freeValue + "\"}]}]";
  }

  private String fullKeyInput(ProfilePropertySetting parent, String lockedValue) {
    return "[{\"id\":" + parent.getId() + ",\"propertyName\":\"contact-lines\",\"multiValued\":true,\"children\":["
        + "{\"propertyName\":\"contact-lines.locked-line\",\"value\":\"" + lockedValue + "\"}]}]";
  }

  @SuppressWarnings("unchecked")
  private List<String> getContactLines(String username, String key) {
    Object lines = identityManager.getOrCreateUserIdentity(username).getProfile().getProperty(CONTACT_LINES);
    return ((List<Map<String, String>>) lines).stream()
                                              .filter(line -> key.equals(line.get("key")))
                                              .map(line -> line.get("value"))
                                              .toList();
  }

  private ProfilePropertySetting getStoredSetting(String name) {
    return profilePropertyService.getPropertySettings()
                                 .stream()
                                 .filter(setting -> name.equals(setting.getPropertyName()))
                                 .findFirst()
                                 .orElseThrow();
  }

  public void testUserByEmailResolvesOnlyWhileTheAddressIsShown() throws Exception {
    ProfilePropertySetting emailSetting = profilePropertyService.getProfileSettingByName(Profile.EMAIL);
    boolean storedActive = emailSetting.isActive();
    boolean storedVisible = emailSetting.isVisible();
    Long emailSettingId = emailSetting.getId();
    long johnId = Long.parseLong(johnIdentity.getId());
    String johnAddress = organizationService.getUserHandler().findUserByName("john").getEmail();
    startSessionAs("mary");
    try {
      displayUserEmail(emailSetting, true, true);
      ContainerResponse unknown = service("GET", getURLResource("users/email/nobody.known@platform.com"), "", null, null);
      assertEquals(200, unknown.getStatus());
      assertEquals("{\"id\":\"null\"}", String.valueOf(unknown.getEntity()));

      ContainerResponse shown = service("GET", getURLResource("users/email/" + johnAddress), "", null, null);
      assertEquals(200, shown.getStatus());
      assertTrue(String.valueOf(shown.getEntity()).contains("\"remoteId\":\"john\""));
      assertNotStored(shown);

      String johnDomain = johnAddress.substring(johnAddress.indexOf('@'));
      assertSameAnswer(unknown, service("GET", getURLResource("users/email/*" + johnDomain), "", null, null));
      assertSameAnswer(unknown,
                       service("GET",
                               getURLResource("users/email/" + johnAddress.substring(0, 1) + "*" + johnDomain),
                               "",
                               null,
                               null));

      displayUserEmail(emailSetting, false, true);
      assertSameAnswer(unknown, service("GET", getURLResource("users/email/" + johnAddress), "", null, null));
      displayUserEmail(emailSetting, true, false);
      assertSameAnswer(unknown, service("GET", getURLResource("users/email/" + johnAddress), "", null, null));

      displayUserEmail(emailSetting, true, true);
      profilePropertyService.hidePropertySetting(johnId, emailSettingId);
      assertSameAnswer(unknown, service("GET", getURLResource("users/email/" + johnAddress), "", null, null));
      profilePropertyService.showPropertySetting(johnId, emailSettingId);
      shown = service("GET", getURLResource("users/email/" + johnAddress), "", null, null);
      assertTrue(String.valueOf(shown.getEntity()).contains("\"remoteId\":\"john\""));

      // an administrator resolves every address, the hidden ones and the ones
      // the platform does not display included
      startSessionAs("root", true);
      displayUserEmail(emailSetting, false, false);
      profilePropertyService.hidePropertySetting(johnId, emailSettingId);
      shown = service("GET", getURLResource("users/email/" + johnAddress), "", null, null);
      assertEquals(200, shown.getStatus());
      assertTrue(String.valueOf(shown.getEntity()).contains("\"remoteId\":\"john\""));
      assertNotStored(shown);
      assertSameAnswer(unknown, service("GET", getURLResource("users/email/nobody.known@platform.com"), "", null, null));
    } finally {
      profilePropertyService.showPropertySetting(johnId, emailSettingId);
      displayUserEmail(emailSetting, storedActive, storedVisible);
      endSession();
    }
  }

  /**
   * An address its owner hid is sent to the owner and to the administrators
   * only, in the user's profile and in the users list
   */
  public void testHiddenEmailIsSentToItsOwnerAndAdministratorsOnly() throws Exception {
    ProfilePropertySetting emailSetting = profilePropertyService.getProfileSettingByName(Profile.EMAIL);
    boolean storedActive = emailSetting.isActive();
    boolean storedVisible = emailSetting.isVisible();
    long johnId = Long.parseLong(johnIdentity.getId());
    try {
      displayUserEmail(emailSetting, true, true);
      String johnAddress = (String) getEmailOfJohn("root", true);
      assertNotNull(johnAddress);
      assertEquals(johnAddress, getEmailOfJohn("mary", false));
      assertEquals(johnAddress, getEmailOfJohnInTheUsersList("mary", false));

      profilePropertyService.hidePropertySetting(johnId, emailSetting.getId());
      assertNull(getEmailOfJohn("mary", false));
      assertNull(getEmailOfJohnInTheUsersList("mary", false));
      assertEquals(johnAddress, getEmailOfJohn("john", false));
      assertEquals(johnAddress, getEmailOfJohnInTheUsersList("john", false));
      assertEquals(johnAddress, getEmailOfJohn("root", true));
      assertEquals(johnAddress, getEmailOfJohnInTheUsersList("root", true));

      profilePropertyService.showPropertySetting(johnId, emailSetting.getId());
      assertEquals(johnAddress, getEmailOfJohn("mary", false));
      assertEquals(johnAddress, getEmailOfJohnInTheUsersList("mary", false));
    } finally {
      profilePropertyService.showPropertySetting(johnId, emailSetting.getId());
      displayUserEmail(emailSetting, storedActive, storedVisible);
      endSession();
    }
  }

  /**
   * While the platform displays no e-mail address, because the property is not
   * active or not visible, an address is sent to its owner and to the
   * administrators only
   */
  public void testEmailIsSentToItsOwnerAndAdministratorsOnlyWhileThePlatformDisplaysEmailAddresses() throws Exception {
    ProfilePropertySetting emailSetting = profilePropertyService.getProfileSettingByName(Profile.EMAIL);
    boolean storedActive = emailSetting.isActive();
    boolean storedVisible = emailSetting.isVisible();
    try {
      displayUserEmail(emailSetting, true, true);
      String johnAddress = (String) getEmailOfJohn("root", true);
      assertNotNull(johnAddress);
      for (boolean[] notDisplayed : new boolean[][] { { false, true }, { true, false } }) {
        displayUserEmail(emailSetting, notDisplayed[0], notDisplayed[1]);
        assertNull(getEmailOfJohn("mary", false));
        assertNull(getEmailOfJohnInTheUsersList("mary", false));
        assertEquals(johnAddress, getEmailOfJohn("john", false));
        assertEquals(johnAddress, getEmailOfJohn("root", true));
        assertEquals(johnAddress, getEmailOfJohnInTheUsersList("root", true));
      }
      displayUserEmail(emailSetting, true, true);
      assertEquals(johnAddress, getEmailOfJohn("mary", false));
    } finally {
      displayUserEmail(emailSetting, storedActive, storedVisible);
      endSession();
    }
  }

  /**
   * The index holds the e-mail addresses their owners hid too, so every search
   * on the e-mail address tells the search whether the viewer may match them
   * all: an administrator may, any other viewer matches the addresses shown to
   * them only, whichever way the search is asked
   */
  public void testEmailSearchMatchesEveryAddressForAdministratorsOnly() throws Exception {
    ProfileSearchConnector profileSearchConnector = mock(ProfileSearchConnector.class);
    RDBMSIdentityStorageImpl rdbmsIdentityStorage = getContainer().getComponentInstanceOfType(RDBMSIdentityStorageImpl.class);
    // read without creating the connector, which the getter does when none is set
    ProfileSearchConnector previousProfileSearchConnector =
                                                          (ProfileSearchConnector) ReflectionTestUtils.getField(rdbmsIdentityStorage,
                                                                                                                "profileSearchConnector");
    rdbmsIdentityStorage.setProfileSearchConnector(profileSearchConnector);
    try {
      for (boolean administrator : new boolean[] { false, true }) {
        String viewer = administrator ? "root" : "mary";

        assertEquals(List.of(searchScope(true, administrator)),
                     getEmailSearchScopeOfProfileSearches(profileSearchConnector,
                                                          viewer,
                                                          administrator,
                                                          () -> service("GET",
                                                                        getURLResource("users?q=jo&searchEmail=true&limit=10&offset=0"),
                                                                        "",
                                                                        null,
                                                                        null,
                                                                        viewer)));
        assertEquals(List.of(searchScope(false, administrator)),
                     getEmailSearchScopeOfProfileSearches(profileSearchConnector,
                                                          viewer,
                                                          administrator,
                                                          () -> service("GET",
                                                                        getURLResource("users?q=jo&limit=10&offset=0"),
                                                                        "",
                                                                        null,
                                                                        null,
                                                                        viewer)));
        assertEquals(List.of(searchScope(false, administrator)),
                     getEmailSearchScopeOfProfileSearches(profileSearchConnector,
                                                          viewer,
                                                          administrator,
                                                          () -> getResponseAs("POST",
                                                                              getURLResource("users/advancedfilter?q=jo&filterType=all&limit=10&offset=0"),
                                                                              "{\"email\":\"jo\"}",
                                                                              viewer)));
      }
    } finally {
      rdbmsIdentityStorage.setProfileSearchConnector(previousProfileSearchConnector);
      endSession();
    }
  }

  /**
   * The service decides who may export which users: a viewer it refuses gets
   * a 403 and any other receives the export, the request reaching the service
   * as asked
   */
  public void testExportIsForbiddenWhenTheServiceRefusesIt() throws Exception {
    AclPlugin previousAclPlugin = userACL.hasAclPlugin(GroupAclPlugin.OBJECT_TYPE) ?
                                                                                   userACL.getAclPlugin(GroupAclPlugin.OBJECT_TYPE) :
                                                                                   null;
    // john is manager of /platform/users only
    userACL.addAclPlugin(new AclPlugin() {
      @Override
      public String getObjectType() {
        return GroupAclPlugin.OBJECT_TYPE;
      }

      @Override
      public boolean hasPermission(String objectId,
                                   String permissionType,
                                   org.exoplatform.services.security.Identity identity) {
        return identity != null
               && StringUtils.equals("john", identity.getUserId())
               && StringUtils.equals("/platform/users", objectId);
      }
    });
    clearInvocations(userExportService);
    when(userExportService.exportUsers(any(UserExportFilter.class), eq("demo"))).thenThrow(new IllegalAccessException());
    try {
      startSessionAs("demo");
      assertEquals(403,
                   service("GET", getURLResource("users?q=jo&searchEmail=true&export=true"), "", null, null, "demo").getStatus());
      verify(userExportService).exportUsers(any(UserExportFilter.class), eq("demo"));

      // a group the viewer does not manage is refused before the export
      startSessionAs("john");
      clearInvocations(userExportService);
      assertEquals(403,
                   service("GET",
                           getURLResource("users?groupId=/platform/administrators&export=true"),
                           "",
                           null,
                           null,
                           "john").getStatus());
      verifyNoInteractions(userExportService);

      assertEquals(200,
                   service("GET",
                           getURLResource("users?groupId=/platform/users&q=jo&searchEmail=true&export=true"),
                           "",
                           null,
                           null,
                           "john").getStatus());
      ArgumentCaptor<UserExportFilter> exportFilter = ArgumentCaptor.forClass(UserExportFilter.class);
      verify(userExportService).exportUsers(exportFilter.capture(), eq("john"));
      assertEquals(List.of("/platform/users"), exportFilter.getValue().getGroupIds());
      assertTrue(exportFilter.getValue().isSearchEmail());
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * The users export answers depend on who exports: the start, the progress
   * and the file download are never stored by a cache
   */
  public void testUsersExportAnswersAreNotStored() throws Exception {
    clearInvocations(userExportService);
    UserExportResult exportResult = new UserExportResult();
    exportResult.setUsername("root");
    exportResult.setExportId("exportOfRoot");
    when(userExportService.exportUsers(any(UserExportFilter.class), eq("root"))).thenReturn(exportResult);
    when(userExportService.getUsersExportResult("exportOfRoot", "root")).thenReturn(exportResult);
    when(userExportService.downloadUsersExport("exportOfRoot",
                                               "root")).thenAnswer(invocation -> new ByteArrayInputStream("username\nroot\n".getBytes(StandardCharsets.UTF_8)));
    try {
      startSessionAs("root", true);
      ContainerResponse start = service("GET", getURLResource("users?export=true"), "", null, null, "root");
      assertEquals(200, start.getStatus());
      assertNotStored(start);

      ContainerResponse progress = service("GET", getURLResource("users?exportId=exportOfRoot"), "", null, null, "root");
      assertEquals(200, progress.getStatus());
      assertNotStored(progress);

      ContainerResponse download = service("GET",
                                           getURLResource("users?exportId=exportOfRoot&download=true"),
                                           "",
                                           null,
                                           null,
                                           "root");
      assertEquals(200, download.getStatus());
      assertNotStored(download);
    } finally {
      endSession();
    }
  }

  private static String searchScope(boolean searchEmail, boolean searchHiddenEmail) {
    return "searchEmail=" + searchEmail + ",searchHiddenEmail=" + searchHiddenEmail;
  }

  private List<String> getEmailSearchScopeOfProfileSearches(ProfileSearchConnector profileSearchConnector,
                                                            String viewer,
                                                            boolean administrator,
                                                            Callable<ContainerResponse> request) throws Exception {
    clearInvocations(profileSearchConnector);
    startSessionAs(viewer, administrator);
    assertEquals(200, request.call().getStatus());
    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(profileSearchConnector, atLeastOnce()).search(any(), filter.capture(), any(), anyLong(), anyLong());
    return filter.getAllValues()
                 .stream()
                 .map(profileFilter -> searchScope(profileFilter.isSearchEmail(), profileFilter.isSearchHiddenEmail()))
                 .distinct()
                 .toList();
  }

  private Object getEmailOfJohn(String viewer, boolean administrator) throws Exception {
    startSessionAs(viewer, administrator);
    ContainerResponse response = service("GET", getURLResource("users/john"), "", null, null, viewer);
    assertEquals(200, response.getStatus());
    return ((DataEntity) response.getEntity()).get("email");
  }

  private Object getEmailOfJohnInTheUsersList(String viewer, boolean administrator) throws Exception {
    startSessionAs(viewer, administrator);
    ContainerResponse response = service("GET", getURLResource("users?limit=10&offset=0"), "", null, null, viewer);
    assertEquals(200, response.getStatus());
    // the list holds the e-mail addresses its viewer may see: no cache stores it
    String cacheControl = String.valueOf(response.getHttpHeaders().getFirst("Cache-Control"));
    assertTrue(cacheControl, cacheControl.contains("no-store"));
    return ((CollectionEntity) response.getEntity()).getEntities()
                                                     .stream()
                                                     .filter(user -> "john".equals(user.get("username")))
                                                     .findFirst()
                                                     .orElseThrow()
                                                     .get("email");
  }

  private void displayUserEmail(ProfilePropertySetting emailSetting, boolean active, boolean visible) {
    emailSetting.setActive(active);
    emailSetting.setVisible(visible);
    profilePropertyService.updatePropertySetting(emailSetting);
  }

  private void assertSameAnswer(ContainerResponse expected, ContainerResponse actual) {
    assertEquals(expected.getStatus(), actual.getStatus());
    assertEquals(String.valueOf(expected.getEntity()), String.valueOf(actual.getEntity()));
    assertNotStored(expected);
    assertNotStored(actual);
  }

  private void assertNotStored(ContainerResponse response) {
    String cacheControl = String.valueOf(response.getHttpHeaders().getFirst("Cache-Control"));
    assertTrue(cacheControl, cacheControl.contains("no-store"));
    assertTrue(cacheControl, cacheControl.contains("private"));
  }

  private void setEditable(ProfilePropertySetting setting, boolean editable) {
    setting.setEditable(editable);
    profilePropertyService.updatePropertySetting(setting);
  }

  private ContainerResponse getResponseAs(String method, String path, String input, String remoteUser) throws Exception {
    byte[] jsonData = input.getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("content-type", "application/json");
    headers.putSingle("content-length", "" + jsonData.length);
    return service(method, path, "", headers, jsonData, remoteUser);
  }

  private void assertOtpRequired(ContainerResponse response) {
    assertNotNull(response);
    assertEquals(String.valueOf(response.getEntity()), 403, response.getStatus());
    assertEquals(UserAccountConfirmation.OTP_REQUIRED, response.getEntity());
  }

  private void assertNotOtpRequired(ContainerResponse response) {
    assertNotNull(response);
    assertFalse(UserAccountConfirmation.OTP_REQUIRED.equals(response.getEntity()));
  }

  public void testIncludeCurrentUserInAdvancedSearchResult() throws Exception {
    startSessionAs("root");
    Identity rootIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Identity maryIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "mary");

    // mock ProfileSearchConnector
    ProfileSearchConnector profileSearchConnector = mock(ProfileSearchConnector.class);
    RDBMSIdentityStorageImpl rdbmsIdentityStorage = getContainer().getComponentInstanceOfType(RDBMSIdentityStorageImpl.class);
    when(profileSearchConnector.search(any(),
                                       any(),
                                       any(),
                                       anyLong(),
                                       anyLong())).thenReturn(Arrays.asList(rootIdentity.getId(),
                                                                            johnIdentity.getId(),
                                                                            maryIdentity.getId()));
    rdbmsIdentityStorage.setProfileSearchConnector(profileSearchConnector);

    Profile profile = rootIdentity.getProfile();
    profile.setProperty("profession", "Developer");
    identityManager.updateProfile(profile, true);
    byte[] jsonData = "{\"profession\":\"Developer\"}".getBytes(StandardCharsets.UTF_8);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("content-type", "application/json");
    headers.putSingle("content-length", "" + jsonData.length);
    ContainerResponse response = service("POST",
                                         getURLResource("users/advancedfilter?offset=0&limit=10&expand=all,spacesCount,relationshipStatus,connectionsCount,binding&filterType=all&returnSize=true"),
                                         "",
                                         headers,
                                         jsonData);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    Object collections = response.getEntity();
    List<? extends DataEntity> entities = ((CollectionEntity) collections).getEntities();
    assertEquals(3, entities.size());
    assertEquals("root", entities.get(0).get("username"));
    endSession();
  }

  public void testGetListManagersAndManagedUsersCount() throws Exception {
    startSessionAs("root");
    Identity rootIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    Identity maryIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "mary");

    // mock ProfileSearchConnector
    ProfileSearchConnector profileSearchConnector = mock(ProfileSearchConnector.class);
    RDBMSIdentityStorageImpl rdbmsIdentityStorage = getContainer().getComponentInstanceOfType(RDBMSIdentityStorageImpl.class);
    when(profileSearchConnector.search(any(),
                                       any(),
                                       any(),
                                       anyLong(),
                                       anyLong())).thenReturn(List.of(maryIdentity.getId()));
    rdbmsIdentityStorage.setProfileSearchConnector(profileSearchConnector);

    Profile rootProfile = rootIdentity.getProfile();
    Map<String, String> values = new HashMap<>();
    List<Map<String, String>> manager = new ArrayList<>();
    values.put("value", "john");
    manager.add(values);
    rootProfile.setProperty("manager", manager);
    identityManager.updateProfile(rootProfile, true);
    MultivaluedMap<String, String> headers = new MultivaluedMapImpl();
    headers.putSingle("content-type", "application/json");
    ContainerResponse response = service("GET",
                                         getURLResource("users/root?expand=settings,manager,managedUsersCount"),
                                         "",
                                         headers,
                                         null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    DataEntity dataEntity = (DataEntity) response.getEntity();
    assertEquals(1, ((List<DataEntity>) dataEntity.get("managers")).size());
    assertEquals(0, (int) dataEntity.get("managedUsersCount"));
    endSession();
  }

  public void testGetUsersByGroupId() throws Exception {
    AclPlugin previousAclPlugin = userACL.hasAclPlugin(GroupAclPlugin.OBJECT_TYPE) ?
                                                                                   userACL.getAclPlugin(GroupAclPlugin.OBJECT_TYPE) :
                                                                                   null;
    // john is manager of /platform/users only
    userACL.addAclPlugin(new AclPlugin() {
      @Override
      public String getObjectType() {
        return GroupAclPlugin.OBJECT_TYPE;
      }

      @Override
      public boolean hasPermission(String objectId,
                                   String permissionType,
                                   org.exoplatform.services.security.Identity identity) {
        return identity != null
               && StringUtils.equals("john", identity.getUserId())
               && StringUtils.equals("/platform/users", objectId);
      }
    });
    try {
      // A simple user can't list the members of a group he doesn't manage
      startSessionAs("demo");
      ContainerResponse response = service("GET",
                                           getURLResource("users?groupId=/platform/administrators&limit=5&offset=0"),
                                           "",
                                           null,
                                           null,
                                           "demo");
      assertNotNull(response);
      assertEquals(403, response.getStatus());

      // Nor export them
      response = service("GET",
                         getURLResource("users?groupId=/platform/administrators&export=true"),
                         "",
                         null,
                         null,
                         "demo");
      assertNotNull(response);
      assertEquals(403, response.getStatus());

      // An organizational unit manager can't list the members of another group
      startSessionAs("john");
      response = service("GET",
                         getURLResource("users?groupId=/platform/administrators&limit=5&offset=0"),
                         "",
                         null,
                         null,
                         "john");
      assertNotNull(response);
      assertEquals(403, response.getStatus());

      // ... but can list the members of a group he manages
      response = service("GET",
                         getURLResource("users?groupId=/platform/users&limit=5&offset=0"),
                         "",
                         null,
                         null,
                         "john");
      assertNotNull(response);
      assertEquals(200, response.getStatus());

      // An administrator can list the members of any group
      startSessionAs("root", true);
      response = service("GET",
                         getURLResource("users?groupId=/platform/administrators&limit=5&offset=0"),
                         "",
                         null,
                         null,
                         "root");
      assertNotNull(response);
      assertEquals(200, response.getStatus());
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * A guest's users list searches only the groups of the spaces the guest is a
   * member of: all of them without a space id, the requested ones the guest is
   * a member of otherwise, and nothing when none is left
   */
  public void testGuestListsOnlyTheMembersOfTheGuestSpaces() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    Space spaceB = createSpaceWithMembers(2, "mary");
    Space spaceC = createSpaceWithMembers(3, "demo");
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("mary");
      assertFalse(spaceService.isMember(spaceC, "mary"));

      List<String> searchedGroupIds = getSearchFilter(searchIdentityManager, "users?limit=10&offset=0", "mary").getGroupIds();
      assertNotNull(searchedGroupIds);
      assertEquals(Set.of(spaceA.getGroupId(), spaceB.getGroupId()), new HashSet<>(searchedGroupIds));
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?spaceId=" + spaceA.getId() + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?spaceId=" + spaceA.getId() + "&spaceId=" + spaceC.getId() + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> service("GET",
                                                 getURLResource("users?spaceId=" + spaceC.getId() + "&limit=10&offset=0&returnSize=true"),
                                                 "",
                                                 null,
                                                 null,
                                                 "mary"));
    } finally {
      endSession();
    }
  }

  /**
   * A space the guest is invited to, or has asked to join, is not one of the
   * guest's spaces: its members are not listed to the guest, with a request
   * that names its space id or its group id, nor without one. The guest, who
   * is a member of space A only, still lists A's members.
   */
  public void testGuestInvitedAndPendingSpacesAddNoMembersToTheLists() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    Space spaceB = createSpaceWithMembers(2, "demo");
    Space spaceC = createSpaceWithMembers(3, "demo");
    spaceService.addInvitedUser(spaceB, "mary");
    spaceService.addPendingUser(spaceC, "mary");
    Space invitedSpace = spaceService.getSpaceById(spaceB.getId());
    assertTrue(spaceService.isInvitedUser(invitedSpace, "mary"));
    assertFalse(spaceService.isMember(invitedSpace, "mary"));
    Space pendingSpace = spaceService.getSpaceById(spaceC.getId());
    assertTrue(spaceService.isPendingUser(pendingSpace, "mary"));
    assertFalse(spaceService.isMember(pendingSpace, "mary"));
    when(continuationService.isPresent("john")).thenReturn(true);
    when(continuationService.isPresent("demo")).thenReturn(true);
    when(continuationService.getConnectedUserIds()).thenReturn(new LinkedHashSet<>(Arrays.asList("john", "demo")));
    // mary may list the members of the three groups she names, so that only
    // the guest restriction narrows them
    AclPlugin previousAclPlugin = grantGroupMembersListing("mary",
                                                           Set.of(spaceA.getGroupId(), spaceB.getGroupId(), spaceC.getGroupId()));
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("mary");
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager, "users?limit=10&offset=0", "mary").getGroupIds());

      String notMemberSpaces = "spaceId=" + spaceB.getId() + "&spaceId=" + spaceC.getId();
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?spaceId=" + spaceA.getId() + "&" + notMemberSpaces + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> service("GET",
                                                 getURLResource("users?" + notMemberSpaces
                                                                + "&limit=10&offset=0&returnSize=true"),
                                                 "",
                                                 null,
                                                 null,
                                                 "mary"));

      String notMemberGroups = "groupId=" + spaceB.getGroupId() + "&groupId=" + spaceC.getGroupId();
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?groupId=" + spaceA.getGroupId() + "&" + notMemberGroups + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> service("GET",
                                                 getURLResource("users?" + notMemberGroups
                                                                + "&limit=10&offset=0&returnSize=true"),
                                                 "",
                                                 null,
                                                 null,
                                                 "mary"));

      assertEquals(List.of("john"), getUsernames("users?status=online&limit=10", "mary"));
      assertEquals(List.of(), getUsernames("users?status=online&" + notMemberSpaces + "&limit=10", "mary"));
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * A guest who excludes themselves keeps the group filter: no viewer identity
   * is set, the group restriction must apply to the search
   */
  public void testGuestExcludingThemselvesKeepsTheGroupFilter() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("mary");
      ProfileFilter filter = getSearchFilter(searchIdentityManager, "users?excludeCurrentUser=true&limit=10&offset=0", "mary");
      assertNull(filter.getViewerIdentity());
      assertEquals(List.of(maryIdentity.getId()), filter.getExcludedIdentityList().stream().map(Identity::getId).toList());
      assertEquals(List.of(spaceA.getGroupId()), filter.getGroupIds());
    } finally {
      endSession();
    }
  }

  /**
   * A guest who is a member of no space gets an empty page from both lists,
   * and no search is made
   */
  public void testGuestInNoSpaceGetsAnEmptyPage() throws Exception {
    createSpaceWithMembers(1, "mary", "john");
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("demo");
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> service("GET",
                                                 getURLResource("users?limit=10&offset=0&returnSize=true"),
                                                 "",
                                                 null,
                                                 null,
                                                 "demo"));
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> getResponseAs("POST",
                                                       getURLResource("users/advancedfilter?filterType=all&limit=10&offset=0&returnSize=true"),
                                                       "{}",
                                                       "demo"));
    } finally {
      endSession();
    }
  }

  /**
   * A guest's online users are the online members of the guest's spaces, each
   * once and within the limit, while an internal user still lists every online
   * user
   */
  public void testGuestOnlineListHoldsOnlyTheMembersOfTheGuestSpaces() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    Space spaceB = createSpaceWithMembers(2, "mary", "john");
    Space spaceC = createSpaceWithMembers(3, "demo");
    when(continuationService.isPresent("john")).thenReturn(true);
    when(continuationService.isPresent("demo")).thenReturn(true);
    when(continuationService.getConnectedUserIds()).thenReturn(new LinkedHashSet<>(Arrays.asList("john", "demo")));
    try {
      startGuestSessionAs("mary");
      assertEquals(List.of("john"), getUsernames("users?status=online&limit=10", "mary"));
      assertEquals(List.of(), getUsernames("users?status=online&spaceId=" + spaceC.getId() + "&limit=10", "mary"));
      assertEquals(List.of("john"),
                   getUsernames("users?status=online&spaceId=" + spaceA.getId() + "&spaceId=" + spaceC.getId() + "&limit=10",
                                "mary"));

      startSessionAs("mary");
      assertEquals(Set.of("john", "demo"), new HashSet<>(getUsernames("users?status=online&limit=10", "mary")));

      addMemberRow(spaceB, "demo");
      startGuestSessionAs("mary");
      assertEquals(Set.of("john", "demo"), new HashSet<>(getUsernames("users?status=online&limit=10", "mary")));
      assertEquals(1, getUsernames("users?status=online&limit=1", "mary").size());
    } finally {
      endSession();
    }
  }

  /**
   * The advanced filter of all users restricts a guest to the groups of the
   * guest's spaces; the connections filter, which lists the viewer's own
   * connections, is unchanged
   */
  public void testGuestAdvancedFilterHoldsOnlyTheMembersOfTheGuestSpaces() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    RelationshipManager connectionsManager = mock(RelationshipManager.class);
    when(connectionsManager.getConnectionsByFilter(any(), any())).thenReturn(listAccessOf());
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(connectionsManager);
    try {
      startGuestSessionAs("mary");
      assertEquals(List.of(spaceA.getGroupId()), getAdvancedFilterSearchFilter(searchIdentityManager, "mary").getGroupIds());

      clearInvocations(searchIdentityManager);
      assertEquals(200,
                   getResponseAs("POST",
                                 getURLResource("users/advancedfilter?filterType=connections&limit=10&offset=0"),
                                 "{}",
                                 "mary").getStatus());
      ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
      verify(connectionsManager).getConnectionsByFilter(argThat(identity -> "mary".equals(identity.getRemoteId())), filter.capture());
      assertNull(filter.getValue().getGroupIds());
      verify(searchIdentityManager, never()).getIdentitiesByProfileFilter(anyString(), any(), anyBoolean());
    } finally {
      endSession();
    }
  }

  /**
   * The identity registry drops a user's identity when the user's spaces or
   * memberships change, once at once and once more ten seconds later (from a
   * thread of its own, while another test runs): a guest whose identity it
   * drops stays a guest, as the identity built again from the organization
   * is a guest too
   */
  public void testGuestStaysAGuestWhenTheirIdentityIsDroppedFromTheRegistry() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("mary");
      getContainer().getComponentInstanceOfType(ConversationRegistry.class).invalidateUser("mary");
      assertNull(getContainer().getComponentInstanceOfType(IdentityRegistry.class).getIdentity("mary"));
      assertEquals(List.of(spaceA.getGroupId()), getAdvancedFilterSearchFilter(searchIdentityManager, "mary").getGroupIds());
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager, "users?limit=10&offset=0", "mary").getGroupIds());
    } finally {
      endSession();
    }
  }

  /**
   * An internal user and an administrator, even one who is also a member of
   * the externals group, keep their lists: no group filter is added
   */
  public void testGuestRestrictionLeavesInternalUsersAndAdministratorsUnchanged() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startSessionAs("mary");
      assertNull(getSearchFilter(searchIdentityManager, "users?limit=10&offset=0", "mary").getGroupIds());
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?spaceId=" + spaceA.getId() + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      ProfileFilter filter = getSearchFilter(searchIdentityManager, "users?excludeCurrentUser=true&limit=10&offset=0", "mary");
      assertNull(filter.getViewerIdentity());
      assertEquals(List.of(maryIdentity.getId()), filter.getExcludedIdentityList().stream().map(Identity::getId).toList());
      assertNull(filter.getGroupIds());
      assertNull(getAdvancedFilterSearchFilter(searchIdentityManager, "mary").getGroupIds());

      startAclSessionAs("root",
                        Set.of(new MembershipEntry("/platform/administrators", "*"),
                               new MembershipEntry("/platform/users", "*"),
                               new MembershipEntry(SpaceUtils.PLATFORM_EXTERNALS_GROUP, "*")));
      assertNull(getSearchFilter(searchIdentityManager, "users?limit=10&offset=0", "root").getGroupIds());
      assertNull(getAdvancedFilterSearchFilter(searchIdentityManager, "root").getGroupIds());
    } finally {
      endSession();
    }
  }

  /**
   * A guest who excludes themselves is left out of the page and of the size of
   * the database search, whether the search finds the guest or not: the default
   * search of internal users does not find an external guest
   */
  public void testGuestExcludingThemselvesIsLeftOutOfTheDatabaseSearch() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    IdentityStorage databaseStorage = registerUserRestWithDatabaseSearch(spaceA, "mary");
    // mary manages the group of space A, which allows her to search every
    // user type in it
    AclPlugin previousAclPlugin = grantGroupMembersListing("mary", Set.of(spaceA.getGroupId()));
    try {
      startGuestSessionAs("mary");
      CollectionEntity members = getCollection("users?limit=10&offset=0&returnSize=true", "mary");
      assertEquals(List.of("john"), getUsernames(members));
      assertEquals(1, members.getSize());
      CollectionEntity others = getCollection("users?excludeCurrentUser=true&limit=10&offset=0&returnSize=true", "mary");
      assertEquals(List.of("john"), getUsernames(others));
      assertEquals(1, others.getSize());

      String everyUserType = "users?groupId=" + spaceA.getGroupId() + "&userType=";
      members = getCollection(everyUserType + "&limit=10&offset=0&returnSize=true", "mary");
      assertEquals(List.of("mary", "john"), getUsernames(members));
      assertEquals(2, members.getSize());
      others = getCollection(everyUserType + "&excludeCurrentUser=true&limit=10&offset=0&returnSize=true", "mary");
      assertEquals(List.of("john"), getUsernames(others));
      assertEquals(1, others.getSize());
      assertEquals(List.of("john"), getUsernames(getCollection(everyUserType + "&excludeCurrentUser=true&limit=1&offset=0", "mary")));
      assertEquals(List.of(), getUsernames(getCollection(everyUserType + "&excludeCurrentUser=true&limit=1&offset=1", "mary")));
      verify(databaseStorage, never()).getIdentitiesWithRelationships(anyString(), any(), any(), anyInt(), anyInt());
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * An internal user who leaves themselves out of a users list narrowed to a
   * space, a group or the internal users gets the other users of that list,
   * with its size, from the database search
   */
  public void testInternalUserLeftOutKeepsTheSpaceAndGroupFilters() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    IdentityStorage databaseStorage = registerUserRestWithDatabaseSearch(spaceA, "demo");
    // mary manages the group of space A
    AclPlugin previousAclPlugin = grantGroupMembersListing("mary", Set.of(spaceA.getGroupId()));
    try {
      startSessionAs("mary");
      String spaceMembers = "users?spaceId=" + spaceA.getId() + "&limit=10&offset=0&returnSize=true";
      CollectionEntity members = getCollection(spaceMembers, "mary");
      assertEquals(List.of("mary", "john"), getUsernames(members));
      assertEquals(2, members.getSize());
      CollectionEntity others = getCollection(spaceMembers + "&excludeCurrentUser=true", "mary");
      assertEquals(List.of("john"), getUsernames(others));
      assertEquals(1, others.getSize());

      String groupMembers = "users?groupId=" + spaceA.getGroupId() + "&limit=10&offset=0&returnSize=true";
      members = getCollection(groupMembers, "mary");
      assertEquals(List.of("mary", "john"), getUsernames(members));
      assertEquals(2, members.getSize());
      others = getCollection(groupMembers + "&excludeCurrentUser=true", "mary");
      assertEquals(List.of("john"), getUsernames(others));
      assertEquals(1, others.getSize());

      others = getCollection("users?excludeCurrentUser=true&limit=10&offset=0&returnSize=true", "mary");
      assertEquals(List.of("root", "john"), getUsernames(others));
      assertEquals(2, others.getSize());
      verify(databaseStorage, never()).getIdentitiesWithRelationships(anyString(), any(), any(), anyInt(), anyInt());
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * A guest's export holds only the guest's own spaces: a requested group or
   * space that is not one of them leaves the export filter, which the export
   * service refuses once no group is left
   * (UserExportServiceTest#testExportWithNoGroupIsRefused); an internal
   * manager's export keeps the groups requested
   */
  public void testGuestExportHoldsOnlyTheGuestSpaces() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    Space spaceB = createSpaceWithMembers(2, "mary");
    Space spaceC = createSpaceWithMembers(3, "demo");
    // mary manages the organizational unit /platform/users and the group of
    // space A
    AclPlugin previousAclPlugin = grantGroupMembersListing("mary", Set.of("/platform/users", spaceA.getGroupId()));
    try {
      startGuestSessionAs("mary");
      UserExportFilter exportFilter = getExportFilter("users?groupId=/platform/users&export=true", "mary");
      assertEquals(List.of(), exportFilter.getGroupIds());
      assertEquals(List.of(), exportFilter.getSpaceIds());

      exportFilter = getExportFilter("users?groupId=/platform/users&groupId=" + spaceA.getGroupId() + "&spaceId=" + spaceB.getId()
          + "&spaceId=" + spaceC.getId() + "&export=true", "mary");
      assertEquals(List.of(spaceA.getGroupId()), exportFilter.getGroupIds());
      assertEquals(List.of(Long.valueOf(spaceB.getId())), exportFilter.getSpaceIds());

      // the guest stays in their own export, so that the group restriction
      // applies to the whole export
      exportFilter = getExportFilter("users?groupId=" + spaceA.getGroupId() + "&excludeCurrentUser=true&export=true", "mary");
      assertFalse(exportFilter.isExcludeCurrentUser());
      assertEquals(List.of(spaceA.getGroupId()), exportFilter.getGroupIds());

      startSessionAs("mary");
      assertEquals(List.of("/platform/users"), getExportFilter("users?groupId=/platform/users&export=true", "mary").getGroupIds());
      assertTrue(getExportFilter("users?groupId=/platform/users&excludeCurrentUser=true&export=true", "mary").isExcludeCurrentUser());
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * A guest who manages an organizational unit lists only the guest's own
   * spaces: a requested group that is not one of them leaves the search, a
   * request left with none searches nothing, and the online list keeps no
   * user of it
   */
  public void testGuestUnitManagerListsOnlyTheGuestSpaces() throws Exception {
    Space spaceA = createSpaceWithMembers(1, "mary", "john");
    createSpaceWithMembers(2, "demo");
    when(continuationService.isPresent("john")).thenReturn(true);
    when(continuationService.isPresent("demo")).thenReturn(true);
    when(continuationService.getConnectedUserIds()).thenReturn(new LinkedHashSet<>(Arrays.asList("john", "demo")));
    // mary manages the organizational unit /platform/users and the group of
    // space A
    AclPlugin previousAclPlugin = grantGroupMembersListing("mary", Set.of("/platform/users", spaceA.getGroupId()));
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    try {
      startGuestSessionAs("mary");
      assertEmptyPageWithoutSearch(searchIdentityManager,
                                   () -> service("GET",
                                                 getURLResource("users?groupId=/platform/users&limit=10&offset=0&returnSize=true"),
                                                 "",
                                                 null,
                                                 null,
                                                 "mary"));
      assertEquals(List.of(spaceA.getGroupId()),
                   getSearchFilter(searchIdentityManager,
                                   "users?groupId=/platform/users&groupId=" + spaceA.getGroupId() + "&limit=10&offset=0",
                                   "mary").getGroupIds());
      assertEquals(List.of(), getUsernames("users?status=online&groupId=/platform/users&limit=10", "mary"));
    } finally {
      if (previousAclPlugin != null) {
        userACL.addAclPlugin(previousAclPlugin);
      }
      endSession();
    }
  }

  /**
   * Lets the given user list the members of the given groups, as the manager
   * of an organizational unit does, and returns the plugin it replaces
   */
  private AclPlugin grantGroupMembersListing(String user, Set<String> groupIds) {
    AclPlugin previousAclPlugin = userACL.hasAclPlugin(GroupAclPlugin.OBJECT_TYPE) ?
                                                                                   userACL.getAclPlugin(GroupAclPlugin.OBJECT_TYPE) :
                                                                                   null;
    userACL.addAclPlugin(new AclPlugin() {
      @Override
      public String getObjectType() {
        return GroupAclPlugin.OBJECT_TYPE;
      }

      @Override
      public boolean hasPermission(String objectId,
                                   String permissionType,
                                   org.exoplatform.services.security.Identity identity) {
        return identity != null
               && StringUtils.equals(user, identity.getUserId())
               && groupIds.contains(objectId);
      }
    });
    return previousAclPlugin;
  }

  /**
   * Registers a users REST service whose search is the platform's own list
   * access over a mocked database storage
   *
   * @param space the space whose members are mary and john
   * @param externalUser the user that is external, null when none is
   * @return the mocked database storage
   */
  private IdentityStorage registerUserRestWithDatabaseSearch(Space space, String externalUser) throws Exception {
    IdentityStorage databaseStorage = mock(IdentityStorage.class);
    when(databaseStorage.getIdentities(anyString(),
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
                                       anyLong())).thenAnswer(invocation -> databaseSearch(space,
                                                                                           externalUser,
                                                                                           invocation.getArgument(4),
                                                                                           invocation.getArgument(8),
                                                                                           invocation.getArgument(7)).stream()
                                                                                                                     .skip(invocation.<Long> getArgument(11))
                                                                                                                     .limit(invocation.<Long> getArgument(12))
                                                                                                                     .toList());
    when(databaseStorage.getIdentitiesByProfileFilterCount(anyString(), any())).thenAnswer(invocation -> {
      ProfileFilter filter = invocation.getArgument(1);
      return databaseSearch(space, externalUser, filter.getUserType(), filter.getGroupIds(), filter.getRemoteIds()).size();
    });
    when(databaseStorage.getIdentitiesWithRelationships(anyString(),
                                                        any(),
                                                        any(),
                                                        anyInt(),
                                                        anyInt())).thenReturn(Stream.of(rootIdentity,
                                                                                        johnIdentity,
                                                                                        maryIdentity,
                                                                                        demoIdentity)
                                                                                    .map(IdentityWithRelationship::new)
                                                                                    .toList());
    when(databaseStorage.countIdentitiesWithRelationships(anyString())).thenReturn(4);
    IdentityManager searchIdentityManager = registerUserRestWithMockedSearch(relationshipManager);
    when(searchIdentityManager.getIdentitiesByProfileFilter(anyString(),
                                                            any(),
                                                            anyBoolean())).thenAnswer(invocation -> new ProfileFilterListAccess(databaseStorage,
                                                                                                                                invocation.getArgument(0),
                                                                                                                                invocation.getArgument(1),
                                                                                                                                invocation.getArgument(2)));
    return databaseStorage;
  }

  /**
   * The database search of the users: the external user is not found by a
   * search of internal users, and is the only one found by a search of
   * external users
   */
  private List<Identity> databaseSearch(Space space,
                                        String externalUser,
                                        String userType,
                                        List<String> groupIds,
                                        List<String> remoteIds) {
    List<Identity> found;
    if (groupIds == null) {
      found = List.of(rootIdentity, johnIdentity, maryIdentity, demoIdentity);
    } else if (groupIds.contains(space.getGroupId())) {
      found = List.of(maryIdentity, johnIdentity);
    } else {
      found = List.of();
    }
    boolean external = "external".equals(userType);
    boolean internal = "internal".equals(userType);
    return found.stream()
                .filter(identity -> remoteIds == null || remoteIds.contains(identity.getRemoteId()))
                .filter(identity -> !(internal || external) || identity.getRemoteId().equals(externalUser) == external)
                .toList();
  }

  private CollectionEntity getCollection(String path, String viewer) throws Exception {
    ContainerResponse response = service("GET", getURLResource(path), "", null, null, viewer);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    return (CollectionEntity) response.getEntity();
  }

  private List<String> getUsernames(CollectionEntity collection) {
    return collection.getEntities().stream().map(user -> String.valueOf(user.get("username"))).toList();
  }

  private UserExportFilter getExportFilter(String path, String viewer) throws Exception {
    clearInvocations(userExportService);
    ContainerResponse response = service("GET", getURLResource(path), "", null, null, viewer);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    ArgumentCaptor<UserExportFilter> exportFilter = ArgumentCaptor.forClass(UserExportFilter.class);
    verify(userExportService).exportUsers(exportFilter.capture(), eq(viewer));
    return exportFilter.getValue();
  }

  private void startGuestSessionAs(String user) throws Exception {
    startAclSessionAs(user,
                      Set.of(new MembershipEntry("/platform/users", "*"),
                             new MembershipEntry(SpaceUtils.PLATFORM_EXTERNALS_GROUP, "*")));
  }

  /**
   * Starts a session whose identity is also the user's ACL identity, from which
   * the space service tells a guest, until the next session or the end of the
   * test.
   * <p>
   * The identity registry drops a user's identity whenever the user's spaces or
   * memberships change, at once and once more ten seconds later, from a thread
   * of its own that runs while whichever test is running then. The ACL identity
   * is built again from the organization when that happens, so the
   * organization holds the externals membership of the session's user too:
   * the identity built again is the same guest.
   */
  private void startAclSessionAs(String user, Set<MembershipEntry> memberships) throws Exception {
    startSessionAs(user, memberships);
    if (memberships.stream().anyMatch(membership -> SpaceUtils.PLATFORM_EXTERNALS_GROUP.equals(membership.getGroup()))
        && organizationService.getMembershipHandler()
                              .findMembershipsByUserAndGroup(user, SpaceUtils.PLATFORM_EXTERNALS_GROUP)
                              .isEmpty()) {
      TestAccountKindPlugin.linkMembership(organizationService, user, "member", SpaceUtils.PLATFORM_EXTERNALS_GROUP);
      externalsSessionUsers.add(user);
    }
    getContainer().getComponentInstanceOfType(IdentityRegistry.class).register(ConversationState.getCurrent().getIdentity());
    aclSessionUsers.add(user);
  }

  @Override
  protected void startSessionAs(String user, Collection<MembershipEntry> memberships) {
    clearAclSessionUsers();
    super.startSessionAs(user, memberships);
  }

  private void clearAclSessionUsers() {
    IdentityRegistry identityRegistry = getContainer().getComponentInstanceOfType(IdentityRegistry.class);
    try {
      for (String user : externalsSessionUsers) {
        TestAccountKindPlugin.removeMemberships(organizationService, user, SpaceUtils.PLATFORM_EXTERNALS_GROUP);
      }
    } catch (Exception e) {
      throw new IllegalStateException("Cannot remove the externals membership of an ACL session user", e);
    } finally {
      externalsSessionUsers.clear();
      aclSessionUsers.forEach(identityRegistry::unregister);
      aclSessionUsers.clear();
    }
  }

  private Space createSpaceWithMembers(int number, String... members) throws Exception {
    Space space = getSpaceInstance(number, "root");
    for (String member : members) {
      addMemberRow(space, member);
    }
    return spaceService.getSpaceById(space.getId());
  }

  /**
   * Registers a users resource whose profile search is a mock answering
   * john, the other identity calls going to the real identity manager
   */
  private IdentityManager registerUserRestWithMockedSearch(RelationshipManager connectionsManager) throws Exception {
    IdentityManager realIdentityManager = identityManager;
    IdentityManager searchIdentityManager = mock(IdentityManager.class);
    when(searchIdentityManager.getOrCreateUserIdentity(anyString())).thenAnswer(invocation -> realIdentityManager.getOrCreateUserIdentity(invocation.getArgument(0)));
    when(searchIdentityManager.getIdentitiesByProfileFilter(anyString(), any(), anyBoolean())).thenAnswer(invocation -> listAccessOf(johnIdentity));
    removeResource(UserRest.class);
    registry(new UserRest(userACL,
                          organizationService,
                          searchIdentityManager,
                          connectionsManager,
                          userStateService,
                          spaceService,
                          uploadService,
                          userExportService,
                          userImportService,
                          imageThumbnailService,
                          profilePropertyServiceSpy,
                          passwordRecoveryService,
                          localeConfigService,
                          settingService,
                          otpService,
                          accountKindService,
                          profileFormFieldService,
                          cookieTokenService,
                          remindPasswordTokenService,
                          onboardingTokenService));
    return searchIdentityManager;
  }

  private ProfileFilter getSearchFilter(IdentityManager searchIdentityManager, String path, String viewer) throws Exception {
    clearInvocations(searchIdentityManager);
    ContainerResponse response = service("GET", getURLResource(path), "", null, null, viewer);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(searchIdentityManager).getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), filter.capture(), eq(true));
    return filter.getValue();
  }

  private ProfileFilter getAdvancedFilterSearchFilter(IdentityManager searchIdentityManager, String viewer) throws Exception {
    clearInvocations(searchIdentityManager);
    ContainerResponse response = getResponseAs("POST",
                                               getURLResource("users/advancedfilter?filterType=all&limit=10&offset=0"),
                                               "{}",
                                               viewer);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(searchIdentityManager).getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), filter.capture(), eq(true));
    return filter.getValue();
  }

  private void assertEmptyPageWithoutSearch(IdentityManager searchIdentityManager,
                                            Callable<ContainerResponse> request) throws Exception {
    clearInvocations(searchIdentityManager);
    ContainerResponse response = request.call();
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    CollectionEntity collection = (CollectionEntity) response.getEntity();
    assertTrue(collection.getEntities().isEmpty());
    assertEquals(0, collection.getSize());
    verify(searchIdentityManager, never()).getIdentitiesByProfileFilter(anyString(), any(), anyBoolean());
  }

  private List<String> getUsernames(String path, String viewer) throws Exception {
    ContainerResponse response = service("GET", getURLResource(path), "", null, null, viewer);
    assertEquals(String.valueOf(response.getEntity()), 200, response.getStatus());
    return ((CollectionEntity) response.getEntity()).getEntities()
                                                     .stream()
                                                     .map(user -> String.valueOf(user.get("username")))
                                                     .toList();
  }

  private static ListAccess<Identity> listAccessOf(Identity... identities) {
    return new ListAccess<Identity>() {
      public Identity[] load(int index, int length) {
        return identities;
      }

      public int getSize() {
        return identities.length;
      }
    };
  }
}
