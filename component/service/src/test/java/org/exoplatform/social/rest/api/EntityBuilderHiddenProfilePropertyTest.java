/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package org.exoplatform.social.rest.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profilelabel.ProfileLabelService;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.rest.entity.ProfileEntity;
import org.exoplatform.social.rest.entity.ProfilePropertySettingEntity;
import org.exoplatform.social.rest.entity.URLEntity;

/**
 * A property its owner hid in the contact information is sent to the owner and
 * to the administrators only: the position field, the contact fields, the
 * listed properties and their sub-fields, and the user card fields, whether the
 * card field is the default one or the one an administrator chose.
 */
public class EntityBuilderHiddenProfilePropertyTest {

  private static final String    OWNER               = "alice";

  private static final String    OWNER_IDENTITY_ID   = "7";

  private static final long      POSITION_SETTING_ID = 1L;

  private static final long      TEAM_SETTING_ID     = 2L;

  private static final String    POSITION            = "Solution Architect";

  private static final String    TEAM                = "Core";

  private static final long      EMAIL_SETTING_ID    = 4L;

  private static final long      MANAGER_SETTING_ID  = 5L;

  private static final String    EMAIL               = "alice@example.com";

  private static final List<String> CONTACT_FIELDS   = List.of(Profile.COMPANY,
                                                               Profile.LOCATION,
                                                               Profile.DEPARTMENT,
                                                               Profile.TEAM,
                                                               Profile.PROFESSION,
                                                               Profile.COUNTRY,
                                                               Profile.CITY,
                                                               Profile.CONTACT_URLS);

  private static final String    PHONES              = "phones";

  private static final long      PHONES_SETTING_ID   = 20L;

  private static final long      WORK_SETTING_ID     = 21L;

  private static final long      HOME_SETTING_ID     = 22L;

  private ProfilePropertyService profilePropertyService;

  private SettingService         settingService;

  private UserACL                userACL;

  private Profile                profile;

  // the profile link reads the account kind through ExoContainerContext: no container here, every lookup answers null
  private MockedStatic<ExoContainerContext> containerContext;

  @Before
  public void setUp() throws Exception {
    containerContext = mockStatic(ExoContainerContext.class);
    profilePropertyService = mock(ProfilePropertyService.class);
    settingService = mock(SettingService.class);
    userACL = mock(UserACL.class);
    OrganizationService organizationService = mock(OrganizationService.class);
    UserHandler userHandler = mock(UserHandler.class);
    when(organizationService.getUserHandler()).thenReturn(userHandler);
    setStaticField("profilePropertyService", profilePropertyService);
    setStaticField("settingService", settingService);
    setStaticField("userACL", userACL);
    setStaticField("organizationService", organizationService);

    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(setting(POSITION_SETTING_ID,
                                                                                              Profile.POSITION));
    when(profilePropertyService.getProfileSettingByName(Profile.TEAM)).thenReturn(setting(TEAM_SETTING_ID, Profile.TEAM));
    when(profilePropertyService.getProfileSettingByName(Profile.CITY)).thenReturn(setting(3L, Profile.CITY));

    Identity identity = new Identity(OWNER_IDENTITY_ID);
    identity.setRemoteId(OWNER);
    profile = new Profile(identity);
    profile.setProperty(Profile.POSITION, POSITION);
    profile.setProperty(Profile.TEAM, TEAM);
  }

  @After
  public void tearDown() throws Exception {
    setStaticField("profilePropertyService", null);
    setStaticField("settingService", null);
    setStaticField("userACL", null);
    setStaticField("organizationService", null);
    setStaticField("identityManager", null);
    ConversationState.setCurrent(null);
    containerContext.close();
  }

  @Test
  public void testHiddenPositionIsNotSentToAnotherUser() {
    hidePosition();
    ProfileEntity entity = buildAs("bob", false);

    assertNull(entity.getPosition());
    assertEquals("", entity.getPrimaryProperty());
    // only the hidden property is withheld
    assertEquals(TEAM, entity.getSecondaryProperty());
  }

  /**
   * Only the property the owner hid is withheld: a hidden team leaves the
   * position on the position key and on the card
   */
  @Test
  public void testPositionIsSentToAnotherUserWhenItsOwnerHidAnotherProperty() {
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(TEAM_SETTING_ID));
    ProfileEntity entity = buildAs("bob", false);

    assertEquals(POSITION, entity.getPosition());
    assertEquals(POSITION, entity.getPrimaryProperty());
    assertEquals("", entity.getSecondaryProperty());
  }

  @Test
  public void testVisiblePositionIsSentToAnotherUser() {
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());
    ProfileEntity entity = buildAs("bob", false);

    assertEquals(POSITION, entity.getPosition());
    assertEquals(POSITION, entity.getPrimaryProperty());
  }

  @Test
  public void testHiddenPositionIsSentToItsOwner() {
    hidePosition();
    ProfileEntity entity = buildAs(OWNER, false);

    assertEquals(POSITION, entity.getPosition());
    assertEquals(POSITION, entity.getPrimaryProperty());
  }

  @Test
  public void testHiddenPositionIsSentToAnAdministrator() {
    hidePosition();
    ProfileEntity entity = buildAs("root", true);

    assertEquals(POSITION, entity.getPosition());
    assertEquals(POSITION, entity.getPrimaryProperty());
  }

  @Test
  public void testHiddenPropertyChosenForACardFieldIsSentToItsOwnerAndAdministratorsOnly() {
    hidePosition();
    doReturn(SettingValue.create(Profile.POSITION)).when(settingService)
                                                   .get(eq(Context.GLOBAL), any(Scope.class), eq("UserCardSecondFieldSetting"));

    assertEquals("", buildAs("bob", false).getSecondaryProperty());
    assertEquals(POSITION, buildAs(OWNER, false).getSecondaryProperty());
    assertEquals(POSITION, buildAs("root", true).getSecondaryProperty());
  }

  /**
   * The owner and the administrators get a property whose setting is not
   * visible, as they get the payload's other fields: their exemption covers the
   * setting's visibility, not only the owner's hidden list, which is never read
   * for them
   */
  @Test
  public void testNonVisiblePositionIsSentToItsOwnerAndAdministratorsOnly() {
    ProfilePropertySetting positionSetting = setting(POSITION_SETTING_ID, Profile.POSITION);
    positionSetting.setVisible(false);
    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(positionSetting);
    when(profilePropertyService.isPropertySettingHiddenable(POSITION_SETTING_ID)).thenReturn(true);
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());

    ProfileEntity otherUserEntity = buildAs("bob", false);
    assertNull(otherUserEntity.getPosition());
    assertEquals("", otherUserEntity.getPrimaryProperty());
    for (ProfileEntity entity : List.of(buildAs(OWNER, false), buildAs("root", true))) {
      assertEquals(POSITION, entity.getPosition());
      assertEquals(POSITION, entity.getPrimaryProperty());
    }
  }

  /**
   * The position follows the rule of the other fields: whether its owner may
   * hide it or not, another user doesn't get a position that isn't visible
   */
  @Test
  public void testNonVisiblePositionThatCannotBeHiddenIsNotSentToAnotherUser() {
    ProfilePropertySetting positionSetting = setting(POSITION_SETTING_ID, Profile.POSITION);
    positionSetting.setVisible(false);
    positionSetting.setHiddenbale(false);
    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(positionSetting);

    ProfileEntity entity = buildAs("bob", false);

    assertNull(entity.getPosition());
    assertEquals("", entity.getPrimaryProperty());
    assertEquals(POSITION, buildAs(OWNER, false).getPosition());
  }

  /** With the settings the platform is shipped with, another user gets the position */
  @Test
  public void testPositionOfTheShippedSettingIsSentToAnotherUser() throws Exception {
    ProfilePropertySetting positionSetting = setting(POSITION_SETTING_ID, Profile.POSITION);
    positionSetting.setVisible(getShippedFlag(Profile.POSITION, "visible"));
    positionSetting.setActive(getShippedFlag(Profile.POSITION, "active"));
    positionSetting.setHiddenbale(getShippedFlag(Profile.POSITION, "hiddenable"));
    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(positionSetting);

    ProfileEntity entity = buildAs("bob", false);

    assertEquals(POSITION, entity.getPosition());
    assertEquals(POSITION, entity.getPrimaryProperty());
  }

  @Test
  public void testUrlsGiveAnotherUserTheShownEntries() {
    ProfilePropertySetting urlsSetting = setting(40L, Profile.CONTACT_URLS);
    ProfilePropertySetting siteSetting = setting(41L, Profile.CONTACT_URLS + ".site");
    siteSetting.setParentId(40L);
    ProfilePropertySetting blogSetting = setting(42L, Profile.CONTACT_URLS + ".blog");
    blogSetting.setParentId(40L);
    List<ProfilePropertySetting> settings = List.of(urlsSetting, siteSetting, blogSetting);
    settings.forEach(s -> when(profilePropertyService.getProfileSettingByName(s.getPropertyName())).thenReturn(s));
    when(profilePropertyService.getProfileSettingById(40L)).thenReturn(urlsSetting);
    when(profilePropertyService.getPropertySettings()).thenReturn(settings);
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(42L));
    profile.setProperty(Profile.CONTACT_URLS,
                        List.of(Map.of("key", "site", "value", "https://site.example"),
                                Map.of("key", "blog", "value", "https://blog.example"),
                                Map.of("value", "https://other.example")));

    assertEquals(List.of("https://site.example", "https://other.example"), urlsOf(buildAs("bob", false)));
    List<String> everyUrl = List.of("https://site.example", "https://blog.example", "https://other.example");
    assertEquals(everyUrl, urlsOf(buildAs(OWNER, false)));
    assertEquals(everyUrl, urlsOf(buildAs("root", true)));
  }

  private static List<String> urlsOf(ProfileEntity entity) {
    return entity.getUrls().stream().map(URLEntity::getUrl).toList();
  }

  /**
   * A card field that holds several values gives another user the entries of
   * the sub-fields shown to them, and the owner and the administrators all of
   * them
   */
  @Test
  public void testCardFieldWithSeveralValuesGivesAnotherUserTheShownEntries() {
    String mobile = "mobile";
    ProfilePropertySetting mobileSetting = setting(30L, mobile);
    ProfilePropertySetting workSetting = setting(31L, mobile + ".work");
    workSetting.setParentId(30L);
    ProfilePropertySetting homeSetting = setting(32L, "home");
    homeSetting.setParentId(30L);
    ProfilePropertySetting privateSetting = setting(33L, mobile + ".private");
    privateSetting.setParentId(30L);
    privateSetting.setVisible(false);
    when(profilePropertyService.getProfileSettingByName(mobile)).thenReturn(mobileSetting);
    when(profilePropertyService.getProfileSettingByName(mobile + ".work")).thenReturn(workSetting);
    when(profilePropertyService.getProfileSettingByName("home")).thenReturn(homeSetting);
    when(profilePropertyService.getProfileSettingByName(mobile + ".private")).thenReturn(privateSetting);
    when(profilePropertyService.getProfileSettingById(30L)).thenReturn(mobileSetting);
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(mobileSetting,
                                                                          workSetting,
                                                                          homeSetting,
                                                                          privateSetting));
    profile.setProperty(mobile,
                        List.of(Map.of("key", "work", "value", "+33 1 11"),
                                Map.of("key", "home", "value", "+33 1 22"),
                                Map.of("key", "private", "value", "+33 1 33"),
                                Map.of("key", "of no setting", "value", "+33 1 55"),
                                Map.of("value", "+33 1 44")));
    doReturn(SettingValue.create(mobile)).when(settingService)
                                         .get(eq(Context.GLOBAL), any(Scope.class), eq("UserDisplayedPhonePropertySetting"));
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(32L));

    String otherUserPhone = buildAs("bob", false).getPhoneProperty();

    assertTrue(otherUserPhone, otherUserPhone.contains("+33 1 11"));
    assertTrue(otherUserPhone, otherUserPhone.contains("+33 1 44"));
    assertTrue(otherUserPhone, otherUserPhone.contains("+33 1 55"));
    // A lookup by the name of an entry would keep a miss in the cache
    verify(profilePropertyService, never()).getProfileSettingByName("of no setting");
    verify(profilePropertyService, never()).getProfileSettingByName(mobile + ".of no setting");
    assertFalse(otherUserPhone, otherUserPhone.contains("+33 1 22"));
    assertFalse(otherUserPhone, otherUserPhone.contains("+33 1 33"));
    for (ProfileEntity entity : List.of(buildAs(OWNER, false), buildAs("root", true))) {
      String phone = entity.getPhoneProperty();
      for (String number : List.of("+33 1 11", "+33 1 22", "+33 1 33", "+33 1 44")) {
        assertTrue(phone, phone.contains(number));
      }
    }
  }

  /**
   * The value that the tags of the profile answers hold changes with the
   * settings those answers read, and with them only
   */
  @Test
  public void testSettingsTagValueFollowsTheSettingsTheAnswersRead() {
    ProfilePropertySetting positionSetting = setting(POSITION_SETTING_ID, Profile.POSITION);
    ProfilePropertySetting teamSetting = setting(TEAM_SETTING_ID, Profile.TEAM);
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(positionSetting, teamSetting));
    int value = EntityBuilder.getProfileSettingsEtagValue();

    assertEquals(value, EntityBuilder.getProfileSettingsEtagValue());
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(teamSetting, positionSetting));
    assertEquals(value, EntityBuilder.getProfileSettingsEtagValue());

    positionSetting.setVisible(false);
    assertNotEquals(value, EntityBuilder.getProfileSettingsEtagValue());
    positionSetting.setVisible(true);
    positionSetting.setActive(true);
    assertNotEquals(value, EntityBuilder.getProfileSettingsEtagValue());
    positionSetting.setActive(false);
    positionSetting.setHiddenbale(true);
    assertNotEquals(value, EntityBuilder.getProfileSettingsEtagValue());
    positionSetting.setHiddenbale(false);
    positionSetting.setParentId(TEAM_SETTING_ID);
    assertNotEquals(value, EntityBuilder.getProfileSettingsEtagValue());
    positionSetting.setParentId(null);
    assertEquals(value, EntityBuilder.getProfileSettingsEtagValue());

    doReturn(SettingValue.create(Profile.TEAM)).when(settingService)
                                               .get(eq(Context.GLOBAL), any(Scope.class), eq("UserDisplayedPhonePropertySetting"));
    assertNotEquals(value, EntityBuilder.getProfileSettingsEtagValue());
  }

  /**
   * Two changes made together, each undoing the weight of the other, still
   * change the value: a setting's flag going one way while the same or the next
   * flag of another setting goes the other way, or two sub-fields exchanging
   * their parents
   */
  @Test
  public void testSettingsTagValueChangesWithTwoChangesThatOffsetEachOther() {
    ProfilePropertySetting company = setting(10L, Profile.COMPANY);
    ProfilePropertySetting department = setting(11L, Profile.DEPARTMENT);
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(company, department));

    company.setVisible(false);
    int companyNotShown = EntityBuilder.getProfileSettingsEtagValue();
    company.setVisible(true);
    department.setVisible(false);
    assertNotEquals(companyNotShown, EntityBuilder.getProfileSettingsEtagValue());

    company.setActive(true);
    int departmentNotShown = EntityBuilder.getProfileSettingsEtagValue();
    company.setActive(false);
    department.setVisible(true);
    assertNotEquals(departmentNotShown, EntityBuilder.getProfileSettingsEtagValue());

    company.setParentId(30L);
    department.setParentId(31L);
    int parents = EntityBuilder.getProfileSettingsEtagValue();
    company.setParentId(31L);
    department.setParentId(30L);
    assertNotEquals(parents, EntityBuilder.getProfileSettingsEtagValue());
  }

  /**
   * The e-mail address of a profile follows the parent of its property: another
   * user gets it only while that parent is visible and not hidden
   */
  @Test
  public void testEmailOfTheProfileFollowsItsParent() {
    ProfilePropertySetting emailSetting = emailSetting();
    emailSetting.setActive(true);
    emailSetting.setParentId(30L);
    ProfilePropertySetting parent = setting(30L, "contactCard");
    when(profilePropertyService.getProfileSettingById(30L)).thenReturn(parent);
    profile.setProperty(Profile.EMAIL, EMAIL);
    assertEquals(EMAIL, buildAs("bob", false).getEmail());

    parent.setVisible(false);
    assertNull(buildAs("bob", false).getEmail());
    assertEquals(EMAIL, buildAs(OWNER, false).getEmail());
    assertEquals(EMAIL, buildAs("root", true).getEmail());

    parent.setVisible(true);
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(30L));
    assertNull(buildAs("bob", false).getEmail());
    assertEquals(EMAIL, buildAs(OWNER, false).getEmail());
  }

  /**
   * The e-mail address a user card displays follows the rule of the e-mail
   * address of the profile: another user gets it when the platform displays
   * e-mail addresses (the e-mail property is active and visible) and the owner
   * did not hide it, the owner and the administrators always
   */
  @Test
  public void testEmailOfTheUserCardIsSentToAnotherUserOnlyWhenTheEmailIsShown() {
    ProfilePropertySetting emailSetting = emailSetting();
    profile.setProperty(Profile.EMAIL, EMAIL);
    doReturn(SettingValue.create(Profile.EMAIL)).when(settingService)
                                                .get(eq(Context.GLOBAL),
                                                     any(Scope.class),
                                                     eq("UserDisplayedEmailPropertySetting"));

    // visible but not active
    assertEquals("", buildAs("bob", false).getEmailProperty());
    assertEquals(EMAIL, buildAs(OWNER, false).getEmailProperty());
    assertEquals(EMAIL, buildAs("root", true).getEmailProperty());

    emailSetting.setActive(true);
    assertEquals(EMAIL, buildAs("bob", false).getEmailProperty());

    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(EMAIL_SETTING_ID));
    assertEquals("", buildAs("bob", false).getEmailProperty());
    assertEquals(EMAIL, buildAs(OWNER, false).getEmailProperty());
    assertEquals(EMAIL, buildAs("root", true).getEmailProperty());
  }

  /**
   * The properties of a profile list the e-mail property to another user only
   * when the platform displays e-mail addresses, and to its owner and the
   * administrators always
   */
  @Test
  public void testEmailPropertyIsListedForAnotherUserOnlyWhenItIsActive() {
    ProfilePropertySetting emailSetting = emailSetting();
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(emailSetting,
                                                                          setting(TEAM_SETTING_ID, Profile.TEAM)));
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(ProfileLabelService.class)).thenReturn(mock(ProfileLabelService.class));

      // visible but not active
      assertEquals(Set.of(Profile.TEAM), listedProperties(false, false));
      assertEquals(Set.of(Profile.TEAM, Profile.EMAIL), listedProperties(true, false));
      assertEquals(Set.of(Profile.TEAM, Profile.EMAIL), listedProperties(false, true));

      emailSetting.setActive(true);
      assertEquals(Set.of(Profile.TEAM, Profile.EMAIL), listedProperties(false, false));

      emailSetting.setVisible(false);
      assertEquals(Set.of(Profile.TEAM), listedProperties(false, false));
      assertTrue(listedProperties(false, true).contains(Profile.EMAIL));
    }
  }

  /**
   * Each contact field follows its own setting: the one its owner hid is sent
   * to the owner and to the administrators only, the others to every viewer
   */
  @Test
  public void testHiddenContactFieldIsSentToItsOwnerAndAdministratorsOnly() {
    Map<String, Long> settingIds = contactFields();
    for (String hiddenField : CONTACT_FIELDS) {
      when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(settingIds.get(hiddenField)));

      ProfileEntity otherUserEntity = buildAs("bob", false);
      for (String field : CONTACT_FIELDS) {
        assertEquals(field + " while " + hiddenField + " is hidden",
                     !field.equals(hiddenField),
                     otherUserEntity.getDataEntity().get(field) != null);
      }
      for (ProfileEntity entity : List.of(buildAs(OWNER, false), buildAs("root", true))) {
        CONTACT_FIELDS.forEach(field -> assertNotNull(field, entity.getDataEntity().get(field)));
      }
    }
  }

  /**
   * A contact field whose setting is not visible, or that has no setting, is
   * sent to the owner and to the administrators only
   */
  @Test
  public void testNonVisibleOrUndeclaredContactFieldIsSentToItsOwnerAndAdministratorsOnly() {
    Map<String, Long> settingIds = contactFields();
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());

    CONTACT_FIELDS.forEach(field -> {
      ProfilePropertySetting nonVisibleSetting = setting(settingIds.get(field), field);
      nonVisibleSetting.setVisible(false);
      when(profilePropertyService.getProfileSettingByName(field)).thenReturn(nonVisibleSetting);
    });
    assertContactFieldsSentToItsOwnerAndAdministratorsOnly();

    CONTACT_FIELDS.forEach(field -> when(profilePropertyService.getProfileSettingByName(field)).thenReturn(null));
    assertContactFieldsSentToItsOwnerAndAdministratorsOnly();
  }

  /**
   * A profile is built once per row of a list: the properties its owner hid are
   * read once for all of its fields
   */
  @Test
  public void testHiddenPropertiesAreReadOncePerProfile() {
    contactFields();
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());

    buildAs("bob", false);

    verify(profilePropertyService, times(1)).getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID));
    verify(profilePropertyService, never()).isPropertyShown(anyLong(), anyString());
  }

  /**
   * A value of a multi-field property is listed to another user while its owner
   * hid neither that sub-field nor the property
   */
  @Test
  public void testHiddenSubFieldValueIsListedForItsOwnerAndAdministratorsOnly() {
    phoneSettings();
    profile.setProperty(PHONES, List.of(Map.of("key", "work", "value", "111"), Map.of("key", "home", "value", "222")));
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(ProfileLabelService.class)).thenReturn(mock(ProfileLabelService.class));

      when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(WORK_SETTING_ID));
      assertEquals(Set.of("phones.home=222"), listedPhones(false, false));
      assertEquals(Set.of("phones.work=111", "phones.home=222"), listedPhones(true, false));
      assertEquals(Set.of("phones.work=111", "phones.home=222"), listedPhones(false, true));

      when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(PHONES_SETTING_ID));
      assertEquals(Set.of(), listedPhones(false, false));
    }
  }

  /**
   * A sub-field that is not visible is listed for its owner and administrators
   * only, whether its parent or its own property holds it
   */
  @Test
  public void testNonVisibleSubFieldIsListedForItsOwnerAndAdministratorsOnly() {
    phoneSettings();
    ProfilePropertySetting work = profilePropertyService.getPropertySettings().get(1);
    work.setVisible(false);
    work.setEditable(true);
    profile.setProperty(PHONES, List.of(Map.of("key", "work", "value", "111"), Map.of("key", "home", "value", "222")));
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(ProfileLabelService.class)).thenReturn(mock(ProfileLabelService.class));

      assertEquals(Set.of("phones.home=222"), listedPhones(false, false));
      assertEquals(Set.of("phones.work=111", "phones.home=222"), listedPhones(true, false));
      assertEquals(Set.of("phones.work=111", "phones.home=222"), listedPhones(false, true));

      profile.setProperty(PHONES, "000");
      profile.setProperty("phones.work", "111");
      profile.setProperty("phones.home", "222");
      assertEquals(Set.of("null=000", "phones.home=222"), listedPhones(false, false));
      assertEquals(Set.of("null=000", "phones.work=111", "phones.home=222"), listedPhones(true, false));
    }
  }

  /**
   * A sub-field stored as a property of its own follows the same rule
   */
  @Test
  public void testHiddenSubFieldPropertyIsListedForItsOwnerAndAdministratorsOnly() {
    phoneSettings();
    profile.setProperty(PHONES, "000");
    profile.setProperty("phones.work", "111");
    profile.setProperty("phones.home", "222");
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(WORK_SETTING_ID));
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(ProfileLabelService.class)).thenReturn(mock(ProfileLabelService.class));

      assertEquals(Set.of("null=000", "phones.home=222"), listedPhones(false, false));
      assertEquals(Set.of("null=000", "phones.work=111", "phones.home=222"), listedPhones(true, false));
      assertEquals(Set.of("null=000", "phones.work=111", "phones.home=222"), listedPhones(false, true));
    }
  }

  /**
   * A sub-field chosen for a card field follows its parent: another user gets it
   * only while the parent property is visible and not hidden
   */
  @Test
  public void testCardSubFieldFollowsItsParent() {
    ProfilePropertySetting phones = setting(PHONES_SETTING_ID, PHONES);
    ProfilePropertySetting work = setting(WORK_SETTING_ID, "phones.work");
    work.setParentId(PHONES_SETTING_ID);
    when(profilePropertyService.getProfileSettingByName("phones.work")).thenReturn(work);
    when(profilePropertyService.getProfileSettingById(PHONES_SETTING_ID)).thenReturn(phones);
    doReturn(SettingValue.create("phones.work")).when(settingService)
                                                .get(eq(Context.GLOBAL),
                                                     any(Scope.class),
                                                     eq("UserDisplayedPhonePropertySetting"));
    profile.setProperty("phones.work", "111");
    assertEquals("111", buildAs("bob", false).getPhoneProperty());

    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(PHONES_SETTING_ID));
    assertEquals("", buildAs("bob", false).getPhoneProperty());
    assertEquals("111", buildAs(OWNER, false).getPhoneProperty());
    assertEquals("111", buildAs("root", true).getPhoneProperty());

    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());
    phones.setVisible(false);
    assertEquals("", buildAs("bob", false).getPhoneProperty());
  }

  @Test
  public void testEmailShownFollowsThePropertyRule() {
    assertFalse(EntityBuilder.isEmailShown(Long.parseLong(OWNER_IDENTITY_ID)));

    when(profilePropertyService.isPropertyShown(Long.parseLong(OWNER_IDENTITY_ID), Profile.EMAIL)).thenReturn(true);
    assertTrue(EntityBuilder.isEmailShown(Long.parseLong(OWNER_IDENTITY_ID)));
  }

  @Test
  public void testHiddenManagerIsSentToItsOwnerAndAdministratorsOnly() throws Exception {
    ProfilePropertySetting managerSetting = setting(MANAGER_SETTING_ID, EntityBuilder.MANAGER);
    when(profilePropertyService.getProfileSettingByName(EntityBuilder.MANAGER)).thenReturn(managerSetting);
    IdentityManager identityManager = mock(IdentityManager.class);
    setStaticField("identityManager", identityManager);
    Identity manager = new Identity("8");
    manager.setRemoteId("carol");
    manager.setProfile(new Profile(manager));
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "carol")).thenReturn(manager);
    @SuppressWarnings("unchecked")
    ListAccess<Identity> managedUsers = mock(ListAccess.class);
    when(identityManager.getIdentitiesByProfileFilter(any(), any(), anyBoolean())).thenReturn(managedUsers);
    profile.setProperty(EntityBuilder.MANAGER, "carol");

    // another field hidden leaves the managers
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(TEAM_SETTING_ID));
    assertEquals(1, managersSeenBy("bob", false).size());

    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(MANAGER_SETTING_ID));
    assertNull(managersSeenBy("bob", false));
    assertEquals(1, managersSeenBy(OWNER, false).size());
    assertEquals(1, managersSeenBy("root", true).size());

    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of());
    managerSetting.setVisible(false);
    assertNull(managersSeenBy("bob", false));
    assertEquals(1, managersSeenBy(OWNER, false).size());
  }

  private List<?> managersSeenBy(String viewer, boolean administrator) {
    buildAs(viewer, administrator);
    return EntityBuilder.buildEntityProfile(profile, null, EntityBuilder.MANAGER).getManagers();
  }

  private void assertContactFieldsSentToItsOwnerAndAdministratorsOnly() {
    ProfileEntity otherUserEntity = buildAs("bob", false);
    CONTACT_FIELDS.forEach(field -> assertNull(field, otherUserEntity.getDataEntity().get(field)));
    for (ProfileEntity entity : List.of(buildAs(OWNER, false), buildAs("root", true))) {
      CONTACT_FIELDS.forEach(field -> assertNotNull(field, entity.getDataEntity().get(field)));
    }
  }

  /**
   * Gives each contact field a value and a visible setting
   *
   * @return the setting id of each field
   */
  private Map<String, Long> contactFields() {
    Map<String, Long> settingIds = new HashMap<>();
    long id = 100L;
    for (String field : CONTACT_FIELDS) {
      when(profilePropertyService.getProfileSettingByName(field)).thenReturn(setting(id, field));
      profile.setProperty(field,
                          Profile.CONTACT_URLS.equals(field) ? List.of(Map.of("value", "https://example.org")) : "value");
      settingIds.put(field, id++);
    }
    return settingIds;
  }

  private void phoneSettings() {
    ProfilePropertySetting phones = setting(PHONES_SETTING_ID, PHONES);
    phones.setMultiValued(true);
    ProfilePropertySetting work = setting(WORK_SETTING_ID, "phones.work");
    work.setParentId(PHONES_SETTING_ID);
    ProfilePropertySetting home = setting(HOME_SETTING_ID, "phones.home");
    home.setParentId(PHONES_SETTING_ID);
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(phones, work, home));
  }

  private Set<String> listedPhones(boolean currentUser, boolean administrator) {
    return EntityBuilder.buildProperties(profile, currentUser, administrator)
                        .stream()
                        .filter(property -> PHONES.equals(property.getPropertyName()))
                        .flatMap(property -> property.getChildren() == null ? Collections.<ProfilePropertySettingEntity> emptyList()
                                                                                        .stream()
                                                                            : property.getChildren().stream())
                        .map(child -> child.getPropertyName() + "=" + child.getValue())
                        .collect(Collectors.toSet());
  }

  private Set<String> listedProperties(boolean currentUser, boolean administrator) {
    return EntityBuilder.buildProperties(profile, currentUser, administrator)
                        .stream()
                        .map(ProfilePropertySettingEntity::getPropertyName)
                        .collect(Collectors.toSet());
  }

  private ProfilePropertySetting emailSetting() {
    ProfilePropertySetting emailSetting = setting(EMAIL_SETTING_ID, Profile.EMAIL);
    emailSetting.setActive(false);
    when(profilePropertyService.getProfileSettingByName(Profile.EMAIL)).thenReturn(emailSetting);
    return emailSetting;
  }

  private static boolean getShippedFlag(String propertyName, String flag) throws Exception {
    File configuration = new File("../../webapp/src/main/webapp/WEB-INF/conf/social-extension/social/profileproperty/"
        + "profile-property-configuration.xml");
    Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(configuration); // NOSONAR
    String value = XPathFactory.newInstance()
                               .newXPath()
                               .evaluate("//object[field[@name='propertyName']/string='" + propertyName + "']/field[@name='"
                                   + flag + "']/boolean", document);
    assertFalse(flag + " of " + propertyName, value.isBlank());
    return Boolean.parseBoolean(value.trim());
  }

  private void hidePosition() {
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(OWNER_IDENTITY_ID))).thenReturn(List.of(POSITION_SETTING_ID));
  }

  private ProfileEntity buildAs(String viewer, boolean administrator) {
    org.exoplatform.services.security.Identity viewerIdentity = new org.exoplatform.services.security.Identity(viewer);
    ConversationState.setCurrent(new ConversationState(viewerIdentity));
    when(userACL.isAdministrator(viewerIdentity)).thenReturn(administrator);
    return EntityBuilder.buildEntityProfile(profile, null, null);
  }

  private static ProfilePropertySetting setting(long id, String propertyName) {
    ProfilePropertySetting setting = new ProfilePropertySetting();
    setting.setId(id);
    setting.setPropertyName(propertyName);
    setting.setVisible(true);
    return setting;
  }

  private void setStaticField(String name, Object value) throws Exception {
    Field field = EntityBuilder.class.getDeclaredField(name);
    field.setAccessible(true); // NOSONAR
    field.set(null, value);
  }

}
