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
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

import io.meeds.social.util.JsonUtils;

public class WelcomeMessageSettingsTest {

  private static final Set<String> LANGUAGES = Set.of("en", "fr");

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


  @Test
  public void shouldAcceptOnlyTheAvatarSizesOfTheDevicePickerButAStoredOne() {
    WelcomeMessageSettings stored = WelcomeMessageSettings.parse("{\"mobile\": {\"avatarSize\": 24}}");
    // A phone size sent back as stored, the other settings changed
    submit(stored, "{\"mobile\": {\"avatarSize\": 24, \"alignment\": \"left\"}}");
    submit(stored, "{\"mobile\": {\"avatarSize\": 64}, \"desktop\": {\"avatarSize\": 160}}");
    assertRefused(stored, "{\"mobile\": {\"avatarSize\": 72}}", "mobile.avatarSize");
    assertRefused(stored, "{\"mobile\": {\"avatarSize\": 44}}", "mobile.avatarSize");
    assertRefused(stored, "{\"desktop\": {\"avatarSize\": 24}}", "desktop.avatarSize");
    assertRefused(stored, "{\"desktop\": {\"avatarSize\": 168}}", "desktop.avatarSize");

    // A size stored off the picker's steps is sent back as it is
    WelcomeMessageSettings offStep = WelcomeMessageSettings.parse("{\"desktop\": {\"avatarSize\": 44}}");
    submit(offStep, "{\"desktop\": {\"avatarSize\": 44, \"alignment\": \"right\"}}");
    assertRefused(offStep, "{\"desktop\": {\"avatarSize\": 52}}", "desktop.avatarSize");
  }

  @Test
  public void shouldRefuseTheValuesTheDrawerDoesNotOffer() {
    WelcomeMessageSettings stored = WelcomeMessageSettings.parse(null);
    assertRefused(stored, "{\"desktop\": {\"avatarPosition\": \"below\"}}", "desktop.avatarPosition");
    assertRefused(stored, "{\"desktop\": {\"text\": \"bye\"}}", "desktop.text");
    assertRefused(stored, "{\"mobile\": {\"alignment\": \"justify\"}}", "mobile.alignment");
  }

  @Test
  public void shouldRefuseAChangedTextTooLongOrInAnotherLanguage() {
    WelcomeMessageSettings stored = WelcomeMessageSettings.parse("{\"desktop\": {\"subtitle\": {\"de\": \"Hallo\"}}}");
    assertRefused(stored, "{\"desktop\": {\"subtitle\": {\"en\": \"%s\"}}}".formatted(StringUtils.repeat('a', 256)), "desktop.subtitle");
    assertRefused(stored, "{\"desktop\": {\"subtitle\": {\"xx\": \"Hi\"}}}", "desktop.subtitle");
    assertRefused(stored,
                  "{\"mobile\": {\"text\": \"custom\", \"customText\": {\"en\": \"%s\"}}}".formatted(StringUtils.repeat('a', 256)),
                  "mobile.customText");
    // A language the platform lost stays, with the text stored in it
    submit(stored, "{\"desktop\": {\"subtitle\": {\"de\": \"Hallo\", \"fr\": \"Salut\"}}}");
  }

  @Test
  public void shouldRefuseAShownCustomTextWithoutTheDefaultLanguage() {
    WelcomeMessageSettings stored = WelcomeMessageSettings.parse(null);
    assertRefused(stored, "{\"desktop\": {\"text\": \"custom\", \"customText\": {\"fr\": \"Salut\"}}}", "desktop.customText");
    submit(stored, "{\"desktop\": {\"text\": \"custom\", \"customText\": {\"en\": \"Hi\", \"fr\": \"Salut\"}}}");
    submit(stored, "{\"desktop\": {\"showText\": false, \"text\": \"custom\", \"customText\": {\"fr\": \"Salut\"}}}");
  }

  private static WelcomeMessageSettings submit(WelcomeMessageSettings stored, String json) {
    return WelcomeMessageSettings.parseSubmitted(json, stored, LANGUAGES, "en");
  }

  private static void assertRefused(WelcomeMessageSettings stored, String json, String setting) {
    assertEquals(setting, assertThrows(IllegalArgumentException.class, () -> submit(stored, json)).getMessage());
  }

}
