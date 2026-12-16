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

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.apache.commons.lang3.StringUtils;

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

  public static final int          MAX_CUSTOM_TEXT_LENGTH = 255;

  public static final String       AVATAR_ABOVE           = "above";

  public static final String       AVATAR_BEFORE          = "before";

  public static final String       DEFAULT_TEXT           = "hello";

  private static final Set<String> TEXTS                  = Set.of(DEFAULT_TEXT, "hi", "welcome", "custom");

  private static final String      LANGUAGE_PATTERN       = "[A-Za-z]{2,3}([-_][A-Za-z0-9]{2,8})*";

  private Boolean                  showAvatar;

  /** In pixels */
  private Integer                  avatarSize;

  private String                   avatarPosition;

  private Boolean                  showText;

  private String                   text;

  /** Custom text by language */
  private Map<String, String>      customText;

  private Boolean                  showFirstName;

  /**
   * @param settings settings as stored or posted, null for the default ones
   * @param defaultAvatarSize avatar size used when none is set
   * @param defaultAvatarPosition avatar position used when none is set or it
   *          is unknown
   * @return complete settings, holding only values the portlet can render
   */
  public static WelcomeMessageDeviceSettings normalize(WelcomeMessageDeviceSettings settings,
                                                       int defaultAvatarSize,
                                                       String defaultAvatarPosition) {
    WelcomeMessageDeviceSettings source = settings == null ? new WelcomeMessageDeviceSettings() : settings;
    int size = source.avatarSize == null ? defaultAvatarSize : source.avatarSize;
    return new WelcomeMessageDeviceSettings(!Boolean.FALSE.equals(source.showAvatar),
                                            Math.clamp(size, MIN_AVATAR_SIZE, MAX_AVATAR_SIZE),
                                            StringUtils.equalsAny(source.avatarPosition, AVATAR_ABOVE, AVATAR_BEFORE) ?
                                                                                                                      source.avatarPosition :
                                                                                                                      defaultAvatarPosition,
                                            !Boolean.FALSE.equals(source.showText),
                                            source.text != null && TEXTS.contains(source.text) ? source.text : DEFAULT_TEXT,
                                            normalizeCustomText(source.customText),
                                            !Boolean.FALSE.equals(source.showFirstName));
  }

  private static Map<String, String> normalizeCustomText(Map<String, String> customText) {
    Map<String, String> result = new TreeMap<>();
    if (customText != null) {
      customText.forEach((language, label) -> {
        if (language.matches(LANGUAGE_PATTERN) && StringUtils.isNotBlank(label)) {
          result.put(language, StringUtils.left(label, MAX_CUSTOM_TEXT_LENGTH));
        }
      });
    }
    return result;
  }

}
