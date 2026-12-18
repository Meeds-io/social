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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

import io.meeds.social.util.JsonUtils;

public class WelcomeMessageSettingsTest {

  @Test
  public void shouldGiveTheDefaultSettingsWhenNoneIsStored() {
    WelcomeMessageSettings expected =
                                    new WelcomeMessageSettings(false,
                                                               new WelcomeMessageDeviceSettings(true, 64, "above", true, "hello", Map.of(), true, true, true, Map.of(), "center"),
                                                               new WelcomeMessageDeviceSettings(true, 40, "before", true, "hello", Map.of(), true, false, false, Map.of(), "center"));
    assertEquals(expected, WelcomeMessageSettings.parse(null));
    assertEquals(expected, WelcomeMessageSettings.parse(""));
    assertEquals(expected, WelcomeMessageSettings.parse("{}"));
  }

  @Test
  public void shouldKeepEachDeviceSettingsThroughStorage() {
    WelcomeMessageSettings settings = WelcomeMessageSettings.parse("""
        {
          "allowHiding": true,
          "desktop": {"showAvatar": false, "avatarSize": 96, "avatarPosition": "before", "showText": false, "text": "welcome", "showFirstName": false, "showDate": false, "showSubtitle": false, "alignment": "right"},
          "mobile": {"text": "custom", "customText": {"en": "Have a great day", "fr": "Belle journée", "pt_BR": " "},
                     "showDate": true, "showSubtitle": true, "subtitle": {"en": "Ready?", "fr": "Prêt ?", "de": ""}, "alignment": "left"}
        }
        """);
    assertTrue(settings.getAllowHiding());
    assertEquals(new WelcomeMessageDeviceSettings(false, 96, "before", false, "welcome", Map.of(), false, false, false, Map.of(), "right"),
                 settings.getDesktop());
    assertEquals("custom", settings.getMobile().getText());
    assertEquals(Map.of("en", "Have a great day", "fr", "Belle journée"), settings.getMobile().getCustomText());
    assertEquals(40, settings.getMobile().getAvatarSize().intValue());
    assertTrue(settings.getMobile().getShowDate());
    assertTrue(settings.getMobile().getShowSubtitle());
    assertEquals(Map.of("en", "Ready?", "fr", "Prêt ?"), settings.getMobile().getSubtitle());
    assertEquals("left", settings.getMobile().getAlignment());
    assertEquals(settings, WelcomeMessageSettings.parse(JsonUtils.toJsonString(settings)));
  }

  @Test
  public void shouldReplaceValuesThePortletCannotRender() {
    WelcomeMessageSettings settings = WelcomeMessageSettings.parse("""
        {
          "desktop": {"avatarSize": 8, "avatarPosition": "under", "text": "bye", "customText": {"<b>": "Text", "en": "%1$s"},
                      "subtitle": {"<b>": "Text", "en": "%1$s"}, "alignment": "justify"},
          "mobile": {"avatarSize": 5000, "avatarPosition": ""}
        }
        """.formatted(StringUtils.repeat('a', 300)));
    assertEquals(32, settings.getDesktop().getAvatarSize().intValue());
    assertEquals("above", settings.getDesktop().getAvatarPosition());
    assertEquals("hello", settings.getDesktop().getText());
    assertEquals(Map.of("en", StringUtils.repeat('a', 255)), settings.getDesktop().getCustomText());
    assertEquals(Map.of("en", StringUtils.repeat('a', 255)), settings.getDesktop().getSubtitle());
    assertEquals("center", settings.getDesktop().getAlignment());
    assertEquals(64, settings.getMobile().getAvatarSize().intValue());
    assertEquals("before", settings.getMobile().getAvatarPosition());
    assertFalse(settings.getAllowHiding());
  }

  @Test
  public void shouldKeepAPhoneAvatarBetween24And64() {
    WelcomeMessageSettings settings = WelcomeMessageSettings.parse("""
        {"desktop": {"avatarSize": 24}, "mobile": {"avatarSize": 8}}
        """);
    assertEquals(32, settings.getDesktop().getAvatarSize().intValue());
    assertEquals(24, settings.getMobile().getAvatarSize().intValue());
    assertEquals(96, WelcomeMessageSettings.parse("{\"desktop\": {\"avatarSize\": 96}}").getDesktop().getAvatarSize().intValue());
  }

  @Test
  public void shouldRefuseUnreadableSettings() {
    assertThrows(IllegalArgumentException.class, () -> WelcomeMessageSettings.parse("{not json"));
  }

}
