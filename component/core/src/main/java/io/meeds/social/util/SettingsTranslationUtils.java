/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
package io.meeds.social.util;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.services.resources.LocaleConfigService;

/**
 * The rules a translated text of an application's settings meets on every
 * write, whichever writes it: the drawer or the layout tools.
 */
public class SettingsTranslationUtils {

  private SettingsTranslationUtils() {
    // Utility class
  }

  /**
   * @param localeConfigService the platform's languages
   * @return the language tags of the platform
   */
  public static Set<String> getPlatformLanguages(LocaleConfigService localeConfigService) {
    Set<String> languages = new HashSet<>();
    localeConfigService.getLocalConfigs().forEach(config -> languages.add(config.getLocale().toLanguageTag()));
    return languages;
  }

  /**
   * @param localeConfigService the platform's languages
   * @return the language tag of the platform's default language
   */
  public static String getDefaultLanguage(LocaleConfigService localeConfigService) {
    return localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag();
  }

  /**
   * @param translations the written texts by language, blank ones ignored
   * @param stored the stored texts, whose languages are kept even when the
   *          platform no longer has them
   * @param maxLength the longest text
   * @param platformLanguages the platform's language tags
   * @return true when every text is in a language of the platform or of the
   *         stored texts, and no longer than the limit
   */
  public static boolean isValid(Map<String, String> translations,
                                Map<String, String> stored,
                                int maxLength,
                                Collection<String> platformLanguages) {
    if (translations == null) {
      return true;
    }
    return translations.entrySet()
                       .stream()
                       .filter(entry -> StringUtils.isNotBlank(entry.getValue()))
                       .allMatch(entry -> entry.getValue().length() <= maxLength
                                          && (platformLanguages.contains(entry.getKey())
                                              || stored != null && stored.containsKey(entry.getKey())));
  }

}
