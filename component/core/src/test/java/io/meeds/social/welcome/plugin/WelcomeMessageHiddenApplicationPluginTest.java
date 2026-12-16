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
package io.meeds.social.welcome.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.service.HiddenApplicationService;

@ExtendWith(MockitoExtension.class)
class WelcomeMessageHiddenApplicationPluginTest {

  private static final String                   TYPE   = "welcomeMessage";

  private static final String                   NAME   = "window";

  private static final ResourceBundle           BUNDLE = new ListResourceBundle() {
                                                         @Override
                                                         protected Object[][] getContents() {
                                                           return new Object[][] { { "welcomeMessage.title", "Message de bienvenue" } };
                                                         }
                                                       };

  @Mock
  private CMSService                            cmsService;

  @Mock
  private HiddenApplicationService              hiddenApplicationService;

  @Mock
  private ResourceBundleService                 resourceBundleService;

  @Mock
  private CMSSetting                            setting;

  @Mock
  private Identity                              identity;

  @InjectMocks
  private WelcomeMessageHiddenApplicationPlugin plugin;

  @Test
  void shouldDescribeTheWindowInTheUserLanguage() {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(setting);
    when(setting.getPageReference()).thenReturn("portal::dw::home");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);
    when(resourceBundleService.getResourceBundle(eq("locale.portlet.WelcomeMessage"), any(Locale.class))).thenReturn(null);
    when(resourceBundleService.getResourceBundle("locale.portlet.WelcomeMessage", Locale.forLanguageTag("pt-BR"))).thenReturn(BUNDLE);

    assertEquals(new HiddenApplication(TYPE, NAME, "Message de bienvenue", "portal::dw::home", true),
                 plugin.getApplication(NAME, "pt_BR"));
    assertNull(plugin.getApplication(NAME, "de").getTitle());
  }

  @Test
  void shouldNotDescribeAWindowWithoutSetting() {
    assertNull(plugin.getApplication(NAME, "en"));
  }

  @Test
  void shouldFollowTheAccessPermissionOfTheWindow() {
    assertFalse(plugin.canView(NAME, identity));
    when(cmsService.hasAccessPermission(identity, TYPE, NAME)).thenReturn(true);
    assertTrue(plugin.canView(NAME, identity));
  }

}
