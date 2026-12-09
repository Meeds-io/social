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
package org.exoplatform.social.core.jpa.search;

import io.meeds.social.translation.service.TranslationService;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertyOption;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.search.domain.Document;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.storage.dao.ConnectionDAO;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.IdentityManagerImpl;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.test.AbstractCoreTest;

import io.meeds.social.core.profileproperty.storage.CachedProfileSettingStorage;
import io.meeds.social.identity.permission.service.UserPermissionService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

@RunWith(MockitoJUnitRunner.class)
public class ProfileIndexingServiceConnectorTest extends AbstractCoreTest {

  private IdentityManager                 identityManager;

  private Identity                        userIdentity;

  @Mock
  private ConnectionDAO                   connectionDAO;

  @Mock
  private IdentityDAO                     identityDAO;

  @Mock
  private UserPermissionService           userPermissionService;

  private ProfilePropertyService          profilePropertyService;

  private ProfileIndexingServiceConnector profileIndexingServiceConnector;
  
  private TranslationService              translationService;

  private UserACL                         userACL;

  @Override
  @Before
  public void setUp() throws Exception {
    super.setUp();
    identityManager = getService(IdentityManagerImpl.class);
    profilePropertyService = getService(ProfilePropertyService.class);
    translationService = getService(TranslationService.class);
    userACL = getService(UserACL.class);
    getService(CachedProfileSettingStorage.class).clearCaches();

    InitParams initParams = new InitParams();
    PropertiesParam params = new PropertiesParam();
    params.setName("constructor.params");
    params.setProperty("index_alias", "profile_alias");
    params.setProperty("index_current", "profile_v2");
    initParams.addParam(params);
    userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    Profile profile = userIdentity.getProfile();
    profile.setProperty("profession", "Developer");

    identityManager.updateProfile(profile, true);
    this.profileIndexingServiceConnector = new ProfileIndexingServiceConnector(initParams,
                                                                               identityManager,
                                                                               identityDAO,
                                                                               connectionDAO,
                                                                               profilePropertyService,
                                                                               translationService,
                                                                               userACL,
                                                                               userPermissionService);
  }

  @Test
  public void testUpdate() {
    Document document = profileIndexingServiceConnector.update(userIdentity.getId());
    assertEquals("Developer", document.getFields().get("profession"));
    profilePropertyService.hidePropertySetting(Long.parseLong(userIdentity.getId()),
                                               profilePropertyService.getProfileSettingByName("profession").getId());
    document = profileIndexingServiceConnector.update(userIdentity.getId());
    assertEquals("hidden", document.getFields().get("profession"));
  }

  /**
   * The position is written before the loop over the settings, which skips a
   * field already written: it is the position's own write that must apply the
   * user's choice to hide it
   */
  @Test
  public void testHiddenPositionIsIndexedAsHidden() {
    long identityId = Long.parseLong(userIdentity.getId());
    long positionSettingId = profilePropertyService.getProfileSettingByName(Profile.POSITION).getId();
    Profile profile = userIdentity.getProfile();
    profile.setProperty(Profile.POSITION, "Solution Architect");
    identityManager.updateProfile(profile, true);
    try {
      assertEquals("Solution Architect", profileIndexingServiceConnector.update(userIdentity.getId()).getFields().get(Profile.POSITION));

      profilePropertyService.hidePropertySetting(identityId, positionSettingId);
      assertEquals("hidden", profileIndexingServiceConnector.update(userIdentity.getId()).getFields().get(Profile.POSITION));

      profilePropertyService.showPropertySetting(identityId, positionSettingId);
      assertEquals("Solution Architect", profileIndexingServiceConnector.update(userIdentity.getId()).getFields().get(Profile.POSITION));
    } finally {
      profilePropertyService.showPropertySetting(identityId, positionSettingId);
      profile.removeProperty(Profile.POSITION);
      identityManager.updateProfile(profile, true);
    }
  }

  /**
   * The document records whether the owner leaves the e-mail address shown,
   * as the positive flag a search made by another viewer requires: the
   * address itself stays indexed for the administrators' search
   */
  @Test
  public void testEmailShownFlagFollowsTheOwnersChoice() {
    long identityId = Long.parseLong(userIdentity.getId());
    long emailSettingId = profilePropertyService.getProfileSettingByName(Profile.EMAIL).getId();
    try {
      Document document = profileIndexingServiceConnector.update(userIdentity.getId());
      assertEquals("true", document.getFields().get(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD));
      assertEquals("emailShown", ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD);

      profilePropertyService.hidePropertySetting(identityId, emailSettingId);
      document = profileIndexingServiceConnector.update(userIdentity.getId());
      assertEquals("false", document.getFields().get(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD));
      assertEquals(userIdentity.getProfile().getEmail(), document.getFields().get(Profile.EMAIL));

      profilePropertyService.showPropertySetting(identityId, emailSettingId);
      document = profileIndexingServiceConnector.update(userIdentity.getId());
      assertEquals("true", document.getFields().get(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD));
    } finally {
      profilePropertyService.showPropertySetting(identityId, emailSettingId);
    }
  }

  @Test
  public void testMappingDeclaresTheEmailShownFlagAsKeyword() {
    assertTrue(profileIndexingServiceConnector.getMapping()
                                              .replaceAll("\\s+", "")
                                              .contains("\"emailShown\":{\"type\":\"keyword\"}"));
  }

  @Test
  public void testIndexDropdownPropertyOptionValue() throws Exception {
    ProfilePropertySetting dropdownListPropertySetting = createProfileSettingDropdownInstance("propDropdownTest");
    ProfilePropertySetting dropdownPropertySetting = profilePropertyService.createPropertySetting(dropdownListPropertySetting);

    Map<Locale, String> labels = new HashMap<>();
    labels.put(Locale.US, "option en");
    labels.put(Locale.FRANCE, "option fr");


    userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    Profile profile = userIdentity.getProfile();
    profile.setProperty("propDropdownTest", dropdownPropertySetting.getPropertyOptions().getFirst().getId());
    identityManager.updateProfile(profile, true);

    Document document = profileIndexingServiceConnector.update(userIdentity.getId());
    assertEquals("option", document.getFields().get("propDropdownTest"));

    translationService.saveTranslationLabels("propertySettingOption",
                                             dropdownPropertySetting.getPropertyOptions().getFirst().getId(),
                                             "optionValue",
                                             labels);

    document = profileIndexingServiceConnector.update(userIdentity.getId());
    assertEquals("option-option fr-option en", document.getFields().get("propDropdownTest"));
  }


  @Test
  public void testIndexDropdownLegacyFreeTextAsTyped() throws Exception {
    // free text stored before the property became a dropdown
    profilePropertyService.createPropertySetting(createProfileSettingDropdownInstance("propDropdownLegacy"));
    Profile profile = userIdentity.getProfile();

    for (String legacyValue : List.of("Senior developer", "1.5", "99999999999999999999")) {
      profile.setProperty("propDropdownLegacy", legacyValue);
      identityManager.updateProfile(profile, true);

      Document document = profileIndexingServiceConnector.update(userIdentity.getId());
      assertEquals(legacyValue, document.getFields().get("propDropdownLegacy"));
    }
  }

  @Test
  public void testIndexDropdownDigitsOfAnotherPropertysOptionAsTyped() throws Exception {
    profilePropertyService.createPropertySetting(createProfileSettingDropdownInstance("propDropdownOwn"));
    ProfilePropertySetting otherSetting =
                                        profilePropertyService.createPropertySetting(createProfileSettingDropdownInstance("propDropdownOther"));
    long otherOptionId = otherSetting.getPropertyOptions().getFirst().getId();
    translationService.saveTranslationLabels("propertySettingOption",
                                             otherOptionId,
                                             "optionValue",
                                             Map.of(Locale.US, "other option en"));
    Profile profile = userIdentity.getProfile();
    profile.setProperty("propDropdownOwn", String.valueOf(otherOptionId));
    identityManager.updateProfile(profile, true);

    Document document = profileIndexingServiceConnector.update(userIdentity.getId());

    assertEquals(String.valueOf(otherOptionId), document.getFields().get("propDropdownOwn"));
  }

  @Test
  public void testIndexMultiValuedDropdownMixingOptionAndLegacyValue() throws Exception {
    ProfilePropertySetting setting = createProfileSettingDropdownInstance("propDropdownMulti");
    setting.setMultiValued(true);
    ProfilePropertySetting created = profilePropertyService.createPropertySetting(setting);
    Profile profile = userIdentity.getProfile();
    profile.setProperty("propDropdownMulti",
                        new ArrayList<>(List.of(multiValue(String.valueOf(created.getPropertyOptions().getFirst().getId())),
                                                multiValue("legacy entry"))));
    identityManager.updateProfile(profile, true);

    Document document = profileIndexingServiceConnector.update(userIdentity.getId());

    assertEquals("option,legacy entry", document.getFields().get("propDropdownMulti"));
  }

  // the shape the profile storage keeps for one value of a multi-valued property
  private static Map<String, String> multiValue(String value) {
    Map<String, String> multiValue = new HashMap<>();
    multiValue.put("key", null);
    multiValue.put("value", value);
    return multiValue;
  }

  private ProfilePropertySetting createProfileSettingDropdownInstance(String propertyName) {
    ProfilePropertySetting profilePropertySetting = new ProfilePropertySetting();
    profilePropertySetting.setActive(true);
    profilePropertySetting.setEditable(true);
    profilePropertySetting.setVisible(true);
    profilePropertySetting.setPropertyName(propertyName);
    profilePropertySetting.setGroupSynchronized(false);
    profilePropertySetting.setMultiValued(false);
    profilePropertySetting.setPropertyType("text");
    profilePropertySetting.setParentId(0L);
    profilePropertySetting.setOrder(0L);
    profilePropertySetting.setDropdownList(true);

    List<ProfilePropertyOption> profilePropertyOptions = Stream.generate(ProfilePropertyOption::new)
                                                               .limit(2)
                                                               .peek(option -> option.setValue("option"))
                                                               .toList();
    profilePropertySetting.setPropertyOptions(profilePropertyOptions);
    return profilePropertySetting;
  }
}
