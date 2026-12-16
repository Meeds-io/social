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
package io.meeds.social.user.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.UserProfile;
import org.exoplatform.services.organization.UserProfileHandler;
import org.exoplatform.services.organization.idm.UserProfileAttributeWriter;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.impl.LocaleConfigImpl;

@RunWith(MockitoJUnitRunner.class)
public class UserLanguageServiceTest {

  private static final String USERNAME = "ayoub";

  @Mock
  private OrganizationService organizationService;

  @Mock
  private LocaleConfigService localeConfigService;

  @Mock
  private UserProfile         userProfile;

  private UserProfileHandler  profileHandler;

  private UserLanguageService userLanguageService;

  @Before
  public void setUp() {
    profileHandler = mock(UserProfileHandler.class, withSettings().extraInterfaces(UserProfileAttributeWriter.class));
    lenient().when(organizationService.getUserProfileHandler()).thenReturn(profileHandler);
    lenient().when(localeConfigService.getLocalConfigs())
             .thenReturn(List.of(localeConfig("en", Locale.ENGLISH),
                                 localeConfig("fr", Locale.FRENCH),
                                 localeConfig("pt_BR", Locale.of("pt", "BR"))));
    userLanguageService = new UserLanguageService(organizationService, localeConfigService);
  }

  @Test
  public void testSaveWritesTheLanguageAlone() throws Exception {
    assertEquals("fr", userLanguageService.saveUserLanguage(USERNAME, "fr"));

    verify(writer()).saveAttribute(USERNAME, UserProfileAttributeWriter.USER_LANGUAGE_ATTRIBUTE, "fr");
    // A profile save would write back the time zone another request changed
    verify(profileHandler, never()).saveUserProfile(any(), anyBoolean());
  }

  @Test
  public void testSaveStoresTheNameThePlatformGivesTheLanguageInEitherForm() throws Exception {
    assertEquals("pt_BR", userLanguageService.saveUserLanguage(USERNAME, "pt-BR"));
    assertEquals("pt_BR", userLanguageService.saveUserLanguage(USERNAME, "pt_BR"));

    verify(writer(), times(2)).saveAttribute(USERNAME,
                                                                 UserProfileAttributeWriter.USER_LANGUAGE_ATTRIBUTE,
                                                                 "pt_BR");
  }

  @Test
  public void testALanguageThePlatformDoesNotOfferIsRefused() throws Exception {
    assertLanguageInvalid("de");
    assertLanguageInvalid("pt");
    assertLanguageInvalid(" ");
    assertLanguageInvalid(null);
    assertThrows(IllegalArgumentException.class, () -> userLanguageService.saveUserLanguage(null, "fr"));

    verify(writer(), never()).saveAttribute(anyString(), anyString(), anyString());
    verify(profileHandler, never()).saveUserProfile(any(), anyBoolean());
  }

  @Test
  public void testSaveFallsBackToAProfileSaveWhereTheStoreCannotWriteOneAttribute() throws Exception {
    UserProfileHandler plainHandler = mock(UserProfileHandler.class);
    when(organizationService.getUserProfileHandler()).thenReturn(plainHandler);
    when(plainHandler.findUserProfileByName(USERNAME)).thenReturn(null);
    when(plainHandler.createUserProfileInstance(USERNAME)).thenReturn(userProfile);

    userLanguageService.saveUserLanguage(USERNAME, "fr");

    verify(userProfile).setAttribute(UserProfileAttributeWriter.USER_LANGUAGE_ATTRIBUTE, "fr");
    verify(plainHandler).saveUserProfile(userProfile, true);
  }

  @Test
  public void testAStoreFailureIsAnIllegalState() throws Exception {
    doThrow(new IllegalStateException("Store is down")).when(writer()).saveAttribute(anyString(), anyString(), anyString());

    assertThrows(IllegalStateException.class, () -> userLanguageService.saveUserLanguage(USERNAME, "fr"));
  }

  private void assertLanguageInvalid(String language) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> userLanguageService.saveUserLanguage(USERNAME, language));
    assertEquals(UserLanguageService.LANGUAGE_INVALID, e.getMessage());
  }

  private UserProfileAttributeWriter writer() {
    return (UserProfileAttributeWriter) profileHandler;
  }

  private static LocaleConfig localeConfig(String localeName, Locale locale) {
    LocaleConfigImpl config = new LocaleConfigImpl();
    config.setLocaleName(localeName);
    config.setLocale(locale);
    return config;
  }

}
