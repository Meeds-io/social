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

import java.util.Collection;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.idm.UserProfileAttributeWriter;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;

import io.meeds.social.user.util.UserProfileAttributeUtils;

/**
 * Saves the language a user chooses in their settings. A language in a page
 * address is never stored in the profile: this is where a user changes their
 * own language.
 */
@Service
public class UserLanguageService {

  /**
   * Code of a language that isn't one of the platform's, answered as 400
   */
  public static final String        LANGUAGE_INVALID = "LANGUAGE:INVALID";

  private final OrganizationService organizationService;

  private final LocaleConfigService localeConfigService;

  public UserLanguageService(OrganizationService organizationService, LocaleConfigService localeConfigService) {
    this.organizationService = organizationService;
    this.localeConfigService = localeConfigService;
  }

  /**
   * Saves the language of a user, alone in their profile, under the name the
   * platform gives it
   *
   * @param  username                 the user to save the language of
   * @param  language                 a platform language, in either form: pt-BR
   *                                    or pt_BR
   * @return                          the name of the language as stored
   * @throws IllegalArgumentException when the user is missing, or with
   *                                    {@link #LANGUAGE_INVALID} when the
   *                                    language isn't one of the platform's
   * @throws IllegalStateException    when the profile can't be written
   */
  public String saveUserLanguage(String username, String language) {
    if (StringUtils.isBlank(username)) {
      throw new IllegalArgumentException("Username is mandatory");
    }
    String localeName = getLocaleName(language);
    if (localeName == null) {
      throw new IllegalArgumentException(LANGUAGE_INVALID);
    }
    try {
      UserProfileAttributeUtils.saveAttribute(organizationService,
                                              username,
                                              UserProfileAttributeWriter.USER_LANGUAGE_ATTRIBUTE,
                                              localeName);
    } catch (Exception e) {
      throw new IllegalStateException("Can't save the language of user " + username, e);
    }
    return localeName;
  }

  private String getLocaleName(String language) {
    Collection<LocaleConfig> configs = localeConfigService.getLocalConfigs();
    if (configs == null || StringUtils.isBlank(language)) {
      return null;
    }
    Locale locale = LocaleContextInfoUtils.getConfiguredLocale(language, configs.stream().map(LocaleConfig::getLocale).toList());
    return locale == null ? null
                          : configs.stream()
                                   .filter(config -> locale.equals(config.getLocale()))
                                   .map(LocaleConfig::getLocaleName)
                                   .findFirst()
                                   .orElse(null);
  }

}
