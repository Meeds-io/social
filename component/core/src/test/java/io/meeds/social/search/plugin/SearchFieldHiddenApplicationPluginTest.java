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
package io.meeds.social.search.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.resources.ResourceBundleService;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.cms.utils.PageContentBlockUtils;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.service.HiddenApplicationService;

@RunWith(MockitoJUnitRunner.class)
public class SearchFieldHiddenApplicationPluginTest {

  private static final String                TYPE   = "searchField";

  private static final String                NAME   = "window";

  private static final ResourceBundle        BUNDLE = new ListResourceBundle() {
                                                      @Override
                                                      protected Object[][] getContents() {
                                                        return new Object[][] { { "searchField.title", "Recherche" } };
                                                      }
                                                    };

  @Mock
  private CMSService                         cmsService;

  @Mock
  private WindowKindService                  windowKindService;

  @Mock
  private LayoutService                      layoutService;

  @Mock
  private UserPortalConfigService            portalConfigService;

  @Mock
  private UserACL                            userAcl;

  @Mock
  private ResourceBundleService              resourceBundleService;

  @Mock
  private HiddenApplicationService           hiddenApplicationService;

  @InjectMocks
  private SearchFieldHiddenApplicationPlugin plugin;

  @Test
  public void shouldDescribeTheWindowWithTheHidingKeptByItsName() {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(new CMSSetting(TYPE, NAME, "portal::dw::home", 0));
    when(resourceBundleService.getResourceBundle("locale.portlet.SearchField", Locale.FRENCH)).thenReturn(BUNDLE);
    Page page = new Page();
    when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);
    Portlet preferences = new Portlet();
    try (MockedStatic<PageContentBlockUtils> blocks = mockStatic(PageContentBlockUtils.class)) {
      blocks.when(() -> PageContentBlockUtils.findWidgetPreferences(layoutService, page, NAME, true)).thenReturn(preferences);

      // Read as the render reads it, by name, whatever the settings still carry
      preferences.setValue("settings", "{\"allowHiding\": false}");
      when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true, false);
      assertEquals(onOwnPage(new HiddenApplication(TYPE, NAME, "Recherche", "portal::dw::home", true)), plugin.getApplication(NAME, "fr"));
      preferences.setValue("settings", "{\"allowHiding\": true}");
      assertEquals(false, plugin.getApplication(NAME, "fr").isAllowHide());
    }
    assertNull(plugin.getApplication("other", "fr"));
  }


  private static HiddenApplication onOwnPage(HiddenApplication application) {
    application.setOwnPage(true);
    return application;
  }

}
