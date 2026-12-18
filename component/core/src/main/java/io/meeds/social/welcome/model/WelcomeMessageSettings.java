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

import io.meeds.social.util.JsonUtils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Settings of a Welcome Message window, stored as JSON in its preferences
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WelcomeMessageSettings {

  public static final int              DEFAULT_DESKTOP_AVATAR_SIZE = 64;

  public static final int              DEFAULT_MOBILE_AVATAR_SIZE  = 40;

  /** Whether each user can hide the message for themselves */
  private Boolean                      allowHiding;

  private WelcomeMessageDeviceSettings desktop;

  private WelcomeMessageDeviceSettings mobile;

  /**
   * @param json settings as stored or posted, blank for the default ones
   * @return complete settings, holding only values the portlet can render
   * @throws IllegalArgumentException when the settings can't be read
   */
  public static WelcomeMessageSettings parse(String json) {
    WelcomeMessageSettings settings;
    try {
      settings = JsonUtils.fromJsonString(json, WelcomeMessageSettings.class);
    } catch (Exception e) {
      throw new IllegalArgumentException("welcomeMessage.settings.invalid", e);
    }
    if (settings == null) {
      settings = new WelcomeMessageSettings();
    }
    return new WelcomeMessageSettings(Boolean.TRUE.equals(settings.allowHiding),
                                      WelcomeMessageDeviceSettings.normalize(settings.desktop,
                                                                             DEFAULT_DESKTOP_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.MIN_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.MAX_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.AVATAR_ABOVE,
                                                                             true),
                                      WelcomeMessageDeviceSettings.normalize(settings.mobile,
                                                                             DEFAULT_MOBILE_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.MIN_MOBILE_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.MAX_MOBILE_AVATAR_SIZE,
                                                                             WelcomeMessageDeviceSettings.AVATAR_BEFORE,
                                                                             false));
  }

}
