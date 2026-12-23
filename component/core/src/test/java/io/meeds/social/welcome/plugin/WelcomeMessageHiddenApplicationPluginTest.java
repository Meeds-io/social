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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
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
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.cms.utils.PageContentBlockUtils;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.service.HiddenApplicationService;

@RunWith(MockitoJUnitRunner.class)
public class WelcomeMessageHiddenApplicationPluginTest {

  private static final String                   TYPE    = "welcomeMessage";

  private static final String                   NAME    = "window";

  private static final String                   ALLOWED = "{\"allowHiding\": true}";

  private static final ResourceBundle           BUNDLE  = new ListResourceBundle() {
                                                          @Override
                                                          protected Object[][] getContents() {
                                                            return new Object[][] { { "welcomeMessage.title", "Message de bienvenue" } };
                                                          }
                                                        };

  @Mock
  private CMSService                            cmsService;

  @Mock
  private WindowKindService                     windowKindService;

  @Mock
  private LayoutService                         layoutService;

  @Mock
  private UserPortalConfigService               portalConfigService;

  @Mock
  private UserACL                               userAcl;

  @Mock
  private ResourceBundleService                 resourceBundleService;

  @Mock
  private Identity                              identity;

  @Mock
  private HiddenApplicationService              hiddenApplicationService;

  @InjectMocks
  private WelcomeMessageHiddenApplicationPlugin plugin;

  @Test
  public void shouldDescribeAPageWindowInTheUserLanguage() {
    recordSetting("portal::dw::home");
    Page page = new Page();
    when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);
    when(resourceBundleService.getResourceBundle(eq("locale.portlet.WelcomeMessage"), any(Locale.class))).thenReturn(null);
    when(resourceBundleService.getResourceBundle("locale.portlet.WelcomeMessage", Locale.forLanguageTag("pt-BR"))).thenReturn(BUNDLE);

    // Kept by name, whatever the settings carry
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true, true, false);
    try (MockedStatic<PageContentBlockUtils> blocks = mockStatic(PageContentBlockUtils.class)) {
      blocks.when(() -> PageContentBlockUtils.findWidgetPreferences(layoutService, page, NAME, true)).thenReturn(preferences(ALLOWED));
      assertEquals(onOwnPage(new HiddenApplication(TYPE, NAME, "Message de bienvenue", "portal::dw::home", true)),
                   plugin.getApplication(NAME, "pt_BR"));
      assertNull(plugin.getApplication(NAME, "de").getTitle());

      assertFalse(plugin.getApplication(NAME, "en").isAllowHide());
      // The window removed from its page is no longer one
      blocks.when(() -> PageContentBlockUtils.findWidgetPreferences(layoutService, page, NAME, true)).thenReturn(null);
      assertNull(plugin.getApplication(NAME, "en"));
    }
  }

  /** A site-layout window's setting records a page of the layout's site: no site is searched for it */
  @Test
  public void shouldReadASiteLayoutWindowInTheLayoutOfItsRecordedSite() {
    recordSetting("portal::dw::home");
    when(windowKindService.isSiteLayoutWindow(NAME, "portal::dw::home")).thenReturn(true);
    PortalConfig site = site("dw");
    when(layoutService.getPortalConfig(SiteKey.portal("dw"))).thenReturn(site);
    when(portalConfigService.getMetaPortal()).thenReturn("meta");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);

    try (MockedStatic<PageContentBlockUtils> blocks = mockStatic(PageContentBlockUtils.class, CALLS_REAL_METHODS)) {
      blocks.when(() -> PageContentBlockUtils.findWidgetPreferences(layoutService, site.getPortalLayout(), NAME, true))
            .thenReturn(preferences(ALLOWED));
      HiddenApplication application = plugin.getApplication(NAME, "en");
      assertNull("It is on every page of the site", application.getPageReference());
      assertTrue(application.isAllowHide());
    }
    // The recorded page deleted or restricted, the site's access right decides
    assertFalse(plugin.canView(NAME, identity));
    when(userAcl.hasAccessPermission(site, identity)).thenReturn(true);
    assertTrue(plugin.canView(NAME, identity));
    verify(layoutService, never()).getSiteNames(any(), anyInt(), anyInt());
    verify(layoutService, never()).getPage(any(PageKey.class));
  }

  @Test
  public void shouldShowAWindowOfTheMetaPortalLayoutOnADisplayedSite() {
    recordSetting("portal::meta::home");
    when(windowKindService.isSiteLayoutWindow(NAME, "portal::meta::home")).thenReturn(true);
    PortalConfig metaSite = site("meta");
    PortalConfig displayedSite = site("hr");
    when(layoutService.getPortalConfig(SiteKey.portal("meta"))).thenReturn(metaSite);
    when(layoutService.getSites(displayedSites())).thenReturn(List.of(site("dw"), displayedSite));
    when(portalConfigService.getMetaPortal()).thenReturn("meta");

    assertFalse(plugin.canView(NAME, identity));
    when(userAcl.hasAccessPermission(displayedSite, identity)).thenReturn(true);
    assertTrue(plugin.canView(NAME, identity));
  }

  @Test
  public void shouldReadASharedLayoutWindowInTheSharedLayoutOfTheSitesItServes() {
    recordSetting(WindowKindService.SHARED_LAYOUT_REFERENCE);
    when(windowKindService.isSharedLayoutWindow(NAME, WindowKindService.SHARED_LAYOUT_REFERENCE)).thenReturn(true);
    when(portalConfigService.getMetaPortal()).thenReturn("meta");
    when(layoutService.getSites(displayedSites())).thenReturn(List.of(site("meta"), site("hr")));
    Container metaLayout = new Container();
    Container hrLayout = new Container();
    metaLayout.setId("meta");
    hrLayout.setId("hr");
    when(layoutService.getSharedLayout("meta")).thenReturn(metaLayout);
    when(layoutService.getSharedLayout("hr")).thenReturn(hrLayout);
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);

    try (MockedStatic<PageContentBlockUtils> blocks = mockStatic(PageContentBlockUtils.class, CALLS_REAL_METHODS)) {
      blocks.when(() -> PageContentBlockUtils.findWidgetPreferences(layoutService, hrLayout, NAME, true)).thenReturn(preferences(ALLOWED));
      HiddenApplication application = plugin.getApplication(NAME, "en");
      assertNull(application.getPageReference());
      assertTrue("Found in the shared layout of a displayed site", application.isAllowHide());
    }

    when(identity.getUserId()).thenReturn("mary");
    assertTrue(plugin.canView(NAME, identity));
    assertFalse(plugin.canView(NAME, null));
    when(identity.getUserId()).thenReturn(IdentityConstants.ANONIM);
    assertFalse(plugin.canView(NAME, identity));
  }

  @Test
  public void shouldNotDescribeAWindowWithoutSetting() {
    assertNull(plugin.getApplication(NAME, "en"));
  }

  @Test
  public void shouldFollowTheAccessPermissionOfAPageWindow() {
    recordSetting("portal::dw::home");
    assertFalse(plugin.canView(NAME, identity));
    when(cmsService.hasAccessPermission(identity, TYPE, NAME)).thenReturn(true);
    assertTrue(plugin.canView(NAME, identity));
  }

  private void recordSetting(String pageReference) {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(new CMSSetting(TYPE, NAME, pageReference, 0));
  }

  private static Portlet preferences(String settings) {
    Portlet preferences = new Portlet();
    preferences.setValue("settings", settings);
    return preferences;
  }

  private static SiteFilter displayedSites() {
    SiteFilter filter = new SiteFilter();
    filter.setSiteType(SiteType.PORTAL);
    filter.setFilterByDisplayed(true);
    filter.setDisplayed(true);
    return filter;
  }

  private static PortalConfig site(String name) {
    PortalConfig site = new PortalConfig("portal", name);
    Container layout = new Container();
    layout.setId(name);
    site.setPortalLayout(layout);
    return site;
  }


  private static HiddenApplication onOwnPage(HiddenApplication application) {
    application.setOwnPage(true);
    return application;
  }

}
