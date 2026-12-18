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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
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
  private LayoutService                         layoutService;

  @Mock
  private UserPortalConfigService               portalConfigService;

  @Mock
  private UserACL                               userAcl;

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
  public void shouldDescribeTheWindowInTheUserLanguage() {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(setting);
    when(setting.getPageReference()).thenReturn("portal::dw::home");
    when(portalConfigService.getMetaPortal()).thenReturn("dw");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);
    when(resourceBundleService.getResourceBundle(eq("locale.portlet.WelcomeMessage"), any(Locale.class))).thenReturn(null);
    when(resourceBundleService.getResourceBundle("locale.portlet.WelcomeMessage", Locale.forLanguageTag("pt-BR"))).thenReturn(BUNDLE);

    assertEquals(new HiddenApplication(TYPE, NAME, "Message de bienvenue", "portal::dw::home", true),
                 plugin.getApplication(NAME, "pt_BR"));
    assertNull(plugin.getApplication(NAME, "de").getTitle());
  }

  @Test
  public void shouldFollowTheSiteOfAWindowInItsLayout() {
    PortalConfig site = site("dw");
    when(layoutService.getPortalConfig(SiteKey.portal("dw"))).thenReturn(site);
    when(setting.getPageReference()).thenReturn("portal::dw::home");

    try (MockedStatic<PageContentBlockUtils> blocks = windowIn(site)) {
      assertNull("It is on every page of the site", plugin.getApplication(NAME, "en").getPageReference());
      // The recorded page deleted or restricted, the site's access right decides
      assertFalse(plugin.canView(NAME, identity));
      when(userAcl.hasAccessPermission(site, identity)).thenReturn(true);
      assertTrue(plugin.canView(NAME, identity));

      Page page = new Page();
      when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);
      blocks.when(() -> PageContentBlockUtils.hasWidgetWithSettingName(layoutService, page, NAME)).thenReturn(true);
      assertEquals("A window its page holds is the page's",
                   "portal::dw::home",
                   plugin.getApplication(NAME, "en").getPageReference());
    }
  }

  @Test
  public void shouldFindAWindowOfTheMetaPortalLayoutShownOnADisplayedSite() {
    PortalConfig metaSite = site("meta");
    PortalConfig displayedSite = site("hr");
    SiteFilter displayedSites = new SiteFilter();
    displayedSites.setSiteType(SiteType.PORTAL);
    displayedSites.setFilterByDisplayed(true);
    displayedSites.setDisplayed(true);
    when(layoutService.getPortalConfig(SiteKey.portal("meta"))).thenReturn(metaSite);
    when(layoutService.getSites(displayedSites)).thenReturn(List.of(site("dw"), displayedSite));
    when(setting.getPageReference()).thenReturn("portal::dw::home");

    try (var _ = windowIn(metaSite)) {
      assertNull(plugin.getApplication(NAME, "en").getPageReference());
      assertFalse(plugin.canView(NAME, identity));
      when(userAcl.hasAccessPermission(displayedSite, identity)).thenReturn(true);
      assertTrue(plugin.canView(NAME, identity));
    }
  }

  @Test
  public void shouldFindAWindowFirstRenderedInTheDraftOfAnotherSite() {
    PortalConfig metaSite = site("meta");
    PortalConfig site = site("hr");
    when(layoutService.getPortalConfig(SiteKey.portal("meta"))).thenReturn(metaSite);
    lenient().when(userAcl.hasAccessPermission(metaSite, identity)).thenReturn(true);
    lenient().when(layoutService.getSites(any())).thenReturn(List.of(metaSite));
    when(layoutService.getSiteNames(SiteType.PORTAL, 0, 1000)).thenReturn(List.of("meta", "hr"));
    when(layoutService.getPortalConfig(SiteKey.portal("hr"))).thenReturn(site);
    when(setting.getPageReference()).thenReturn("portal::global::all-people");

    try (var _ = windowIn(site)) {
      assertNull(plugin.getApplication(NAME, "en").getPageReference());
      assertFalse("The right on a displayed site, of another layout, doesn't count", plugin.canView(NAME, identity));
      when(userAcl.hasAccessPermission(site, identity)).thenReturn(true);
      assertTrue(plugin.canView(NAME, identity));
    }
  }

  private MockedStatic<PageContentBlockUtils> windowIn(PortalConfig site) {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(setting);
    when(setting.getName()).thenReturn(NAME);
    when(portalConfigService.getMetaPortal()).thenReturn("meta");
    Container layout = site.getPortalLayout();
    MockedStatic<PageContentBlockUtils> blocks = mockStatic(PageContentBlockUtils.class);
    blocks.when(() -> PageContentBlockUtils.hasWidgetWithSettingName(layoutService, layout, NAME)).thenReturn(true);
    return blocks;
  }

  private PortalConfig site(String name) {
    PortalConfig site = new PortalConfig("portal", name);
    Container layout = new Container();
    layout.setId(name);
    site.setPortalLayout(layout);
    return site;
  }

  @Test
  public void shouldShowAWindowOfTheSharedLayoutToEveryNamedUserWithNoPage() {
    when(cmsService.getSetting(TYPE, NAME)).thenReturn(setting);
    when(setting.getPageReference()).thenReturn(WindowKindService.SHARED_LAYOUT_REFERENCE);

    assertNull(plugin.getApplication(NAME, "en").getPageReference());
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
  public void shouldFollowTheAccessPermissionOfTheWindow() {
    assertFalse(plugin.canView(NAME, identity));
    when(cmsService.hasAccessPermission(identity, TYPE, NAME)).thenReturn(true);
    assertTrue(plugin.canView(NAME, identity));
  }

}
