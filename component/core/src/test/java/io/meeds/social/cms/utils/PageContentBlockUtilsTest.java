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
package io.meeds.social.cms.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;

@RunWith(MockitoJUnitRunner.class)
public class PageContentBlockUtilsTest {

  @Mock
  private LayoutService layoutService;

  @Test
  public void shouldFindTheStoredPreferencesOfTheWindowCarryingTheName() {
    PersistentApplicationState state = new PersistentApplicationState("12");
    Portlet preferences = preferences("window");
    when(layoutService.load(state)).thenReturn(preferences);
    PersistentApplicationState otherState = new PersistentApplicationState("11");
    when(layoutService.load(otherState)).thenReturn(preferences("other"));
    Container layout = layout(window(otherState), layout(window(state)));

    assertSame(preferences, PageContentBlockUtils.findWidgetPreferences(layoutService, layout, "window"));
    assertTrue(PageContentBlockUtils.hasWidgetWithSettingName(layoutService, layout, "window"));
    assertNull(PageContentBlockUtils.findWidgetPreferences(layoutService, layout, "missing"));
    assertFalse(PageContentBlockUtils.hasWidgetWithSettingName(layoutService, layout, "missing"));
  }

  /** A configured layout, a shared layout's, holds its windows' preferences in the windows themselves */
  @Test
  public void shouldReadThePreferencesOfAConfiguredWindow() {
    Portlet preferences = preferences("window");
    Container layout = layout(window(new TransientApplicationState("social/WelcomeMessage", preferences)),
                              window(new TransientApplicationState("social/SearchField")));

    assertSame(preferences, PageContentBlockUtils.findWidgetPreferences(layoutService, layout, "window"));
    assertEquals(Set.of("window"), PageContentBlockUtils.collectWidgetSettingNames(layoutService, layout));
  }

  /** A window in its site's layout or in the meta portal's is listed with no page; else its own page is checked */
  @Test
  public void shouldListAWindowWithItsPageUnlessALayoutHoldsIt() {
    Page page = new Page();
    page.setChildren(new ArrayList<>(List.of(window(new TransientApplicationState("content/Links", preferences("onPage"))))));
    when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);
    PortalConfig site = new PortalConfig();
    site.setPortalLayout(layout(window(new TransientApplicationState("content/Links", preferences("inSiteLayout")))));
    when(layoutService.getPortalConfig(SiteKey.portal("dw"))).thenReturn(site);
    PortalConfig metaPortal = new PortalConfig();
    metaPortal.setPortalLayout(layout(window(new TransientApplicationState("content/Links", preferences("inMetaLayout")))));
    when(layoutService.getPortalConfig(SiteKey.portal("global"))).thenReturn(metaPortal);

    assertEquals("portal::dw::home", PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "onPage"));
    assertNull(PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "inSiteLayout"));
    assertNull(PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "inMetaLayout"));
    assertEquals("portal::dw::home", PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "removed"));
    assertEquals("not a reference", PageContentBlockUtils.getListedPageReference(layoutService, "not a reference", "global", "removed"));
  }

  /** A window whose preferences cannot be read is not a removed one */
  @Test(expected = IllegalStateException.class)
  public void shouldFailTheListingOnAWindowItCannotRead() {
    PersistentApplicationState state = new PersistentApplicationState("12");
    when(layoutService.load(state)).thenThrow(new IllegalArgumentException("unreadable"));
    Page page = new Page();
    page.setChildren(new ArrayList<>(List.of(window(state))));
    when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);

    PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "window");
  }

  /** A window that cannot be read hides neither a readable one placed after it, nor a removed one */
  @Test
  public void shouldFindAWindowPlacedAfterOneItCannotRead() {
    PersistentApplicationState unreadable = new PersistentApplicationState("12");
    when(layoutService.load(unreadable)).thenThrow(new IllegalArgumentException("unreadable"));
    Portlet preferences = preferences("window");
    Container layout = layout(window(unreadable), layout(window(new TransientApplicationState("content/Links", preferences))));
    assertSame(preferences, PageContentBlockUtils.findWidgetPreferences(layoutService, layout, "window", true));

    Page page = new Page();
    page.setChildren(new ArrayList<>(List.of(window(unreadable),
                                             window(new TransientApplicationState("content/Links", preferences("window"))))));
    when(layoutService.getPage(PageKey.parse("portal::dw::home"))).thenReturn(page);
    assertEquals("portal::dw::home", PageContentBlockUtils.getListedPageReference(layoutService, "portal::dw::home", "global", "window"));

    // Not found elsewhere, the unreadable window may be the one searched
    assertThrows(IllegalStateException.class,
                 () -> PageContentBlockUtils.findWidgetPreferences(layoutService, layout, "missing", true));
  }

  private static Portlet preferences(String name) {
    Portlet preferences = new Portlet();
    preferences.setValue(PageContentBlockUtils.WIDGET_SETTING_NAME_PREFERENCE, name);
    return preferences;
  }

  private static Application window(ApplicationState state) {
    Application application = Application.createPortletApplication();
    application.setState(state);
    return application;
  }

  private static Container layout(ModelObject... children) {
    Container container = new Container();
    container.setChildren(new ArrayList<>(List.of(children)));
    return container;
  }

}
