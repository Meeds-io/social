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
package io.meeds.social.welcome.model;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.apache.commons.lang3.StringUtils;

import io.meeds.social.util.SettingsTranslationUtils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What the welcome message shows on one kind of screen, desktop or mobile
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WelcomeMessageDeviceSettings {

  public static final int          MIN_AVATAR_SIZE        = 32;

  public static final int          MAX_AVATAR_SIZE        = 160;

  public static final int          MIN_MOBILE_AVATAR_SIZE = 24;

  public static final int          MAX_MOBILE_AVATAR_SIZE = 64;

  public static final int          MAX_CUSTOM_TEXT_LENGTH = 255;

  public static final int          MAX_SUBTITLE_LENGTH    = 255;

  public static final String       AVATAR_ABOVE           = "above";

  public static final String       AVATAR_BEFORE          = "before";

  public static final String       DEFAULT_TEXT           = "hello";

  public static final String       ALIGNMENT_LEFT         = "left";

  public static final String       ALIGNMENT_CENTER       = "center";

  public static final String       ALIGNMENT_RIGHT        = "right";

  public static final int          AVATAR_SIZE_STEP       = 8;

  public static final String       CUSTOM                 = "custom";

  public static final String       AVATAR_SIZE            = "avatarSize";

  public static final String       AVATAR_POSITION        = "avatarPosition";

  public static final String       TEXT_FIELD             = "text";

  public static final String       CUSTOM_TEXT            = "customText";

  public static final String       SUBTITLE_FIELD         = "subtitle";

  public static final String       ALIGNMENT_FIELD        = "alignment";

  private static final Set<String> TEXTS                  = Set.of(DEFAULT_TEXT, "hi", "welcome", CUSTOM);

  private static final String      LANGUAGE_PATTERN       = "[A-Za-z]{2,3}(?:[-_][A-Za-z0-9]{2,8})*+";

  private Boolean                  showAvatar;

  /** In pixels */
  private Integer                  avatarSize;

  private String                   avatarPosition;

  private Boolean                  showText;

  private String                   text;

  /** Custom text by language */
  private Map<String, String>      customText;

  private Boolean                  showFirstName;

  private Boolean                  showDate;

  private Boolean                  showSubtitle;

  /** Subtitle by language, empty for the one the platform translates */
  private Map<String, String>      subtitle;

  private String                   alignment;

  /**
   * @param settings settings as stored or posted, null for the default ones
   * @param defaultAvatarSize avatar size used when none is set
   * @param minAvatarSize smallest avatar size of the device
   * @param maxAvatarSize largest avatar size of the device
   * @param defaultAvatarPosition avatar position used when none is set or it
   *          is unknown
   * @param defaultShowDetails whether the date and the subtitle show when it
   *          is not set
   * @return complete settings, holding only values the portlet can render
   */
  public static WelcomeMessageDeviceSettings normalize(WelcomeMessageDeviceSettings settings,
                                                       int defaultAvatarSize,
                                                       int minAvatarSize,
                                                       int maxAvatarSize,
                                                       String defaultAvatarPosition,
                                                       boolean defaultShowDetails) {
    WelcomeMessageDeviceSettings source = settings == null ? new WelcomeMessageDeviceSettings() : settings;
    int size = source.avatarSize == null ? defaultAvatarSize : source.avatarSize;
    return new WelcomeMessageDeviceSettings(!Boolean.FALSE.equals(source.showAvatar),
                                            Math.clamp(size, minAvatarSize, maxAvatarSize),
                                            StringUtils.equalsAny(source.avatarPosition, AVATAR_ABOVE, AVATAR_BEFORE) ?
                                                                                                                      source.avatarPosition :
                                                                                                                      defaultAvatarPosition,
                                            !Boolean.FALSE.equals(source.showText),
                                            source.text != null && TEXTS.contains(source.text) ? source.text : DEFAULT_TEXT,
                                            normalizeTranslations(source.customText, MAX_CUSTOM_TEXT_LENGTH),
                                            !Boolean.FALSE.equals(source.showFirstName),
                                            source.showDate == null ? defaultShowDetails : source.showDate,
                                            source.showSubtitle == null ? defaultShowDetails : source.showSubtitle,
                                            normalizeTranslations(source.subtitle, MAX_SUBTITLE_LENGTH),
                                            StringUtils.equalsAny(source.alignment, ALIGNMENT_LEFT, ALIGNMENT_RIGHT) ?
                                                                                                                     source.alignment :
                                                                                                                     ALIGNMENT_CENTER);
  }

  /**
   * The rules every writer applies, the drawer and the layout tools; a value
   * the device already stores is accepted as it is.
   *
   * @param stored the device's stored settings
   * @param changed whether the device's settings differ from the stored ones
   * @param mobile whether these are the mobile settings
   * @param platformLanguages the platform's language tags
   * @param defaultLanguage the platform's default language tag
   * @throws IllegalArgumentException naming the refused setting
   */
  public void check(WelcomeMessageDeviceSettings stored,
                    boolean changed,
                    boolean mobile,
                    Collection<String> platformLanguages,
                    String defaultLanguage) {
    int minSize = mobile ? MIN_MOBILE_AVATAR_SIZE : MIN_AVATAR_SIZE;
    int maxSize = mobile ? MAX_MOBILE_AVATAR_SIZE : MAX_AVATAR_SIZE;
    if (avatarSize != null && !avatarSize.equals(stored.avatarSize)
        && (avatarSize < minSize || avatarSize > maxSize || avatarSize % AVATAR_SIZE_STEP != 0)) {
      throw new IllegalArgumentException(AVATAR_SIZE);
    } else if (avatarPosition != null && !StringUtils.equalsAny(avatarPosition, AVATAR_ABOVE, AVATAR_BEFORE)) {
      throw new IllegalArgumentException(AVATAR_POSITION);
    } else if (text != null && !TEXTS.contains(text)) {
      throw new IllegalArgumentException(TEXT_FIELD);
    } else if (alignment != null && !StringUtils.equalsAny(alignment, ALIGNMENT_LEFT, ALIGNMENT_CENTER, ALIGNMENT_RIGHT)) {
      throw new IllegalArgumentException(ALIGNMENT_FIELD);
    }
    checkTranslations(customText, stored.customText, MAX_CUSTOM_TEXT_LENGTH, platformLanguages, CUSTOM_TEXT);
    checkTranslations(subtitle, stored.subtitle, MAX_SUBTITLE_LENGTH, platformLanguages, SUBTITLE_FIELD);
    // The text in the default language is the one shown when a translation is missing
    if (changed && !Boolean.FALSE.equals(showText) && CUSTOM.equals(text)
        && !normalizeTranslations(customText, MAX_CUSTOM_TEXT_LENGTH).containsKey(defaultLanguage)) {
      throw new IllegalArgumentException(CUSTOM_TEXT);
    }
  }

  private static void checkTranslations(Map<String, String> translations,
                                        Map<String, String> stored,
                                        int maxLength,
                                        Collection<String> platformLanguages,
                                        String setting) {
    if (!normalizeTranslations(translations, maxLength).equals(stored)
        && !SettingsTranslationUtils.isValid(translations, stored, maxLength, platformLanguages)) {
      throw new IllegalArgumentException(setting);
    }
  }

  private static Map<String, String> normalizeTranslations(Map<String, String> translations, int maxLength) {
    Map<String, String> result = new TreeMap<>();
    if (translations != null) {
      translations.forEach((language, label) -> {
        if (language.matches(LANGUAGE_PATTERN) && StringUtils.isNotBlank(label)) {
          result.put(language, StringUtils.left(label, maxLength));
        }
      });
    }
    return result;
  }

}
