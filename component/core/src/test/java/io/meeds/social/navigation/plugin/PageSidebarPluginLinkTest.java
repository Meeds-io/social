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
 * along with this program; if not, write to the Free Software Foundation, Inc.,
 * 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.social.navigation.plugin;

import static io.meeds.social.navigation.plugin.AbstractLayoutSidebarPlugin.NODE_ID_PROP_NAME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.PageType;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.NodeData;
import org.exoplatform.portal.mop.navigation.NodeState;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.DescriptionService;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;

import io.meeds.portal.navigation.constant.SidebarItemType;
import io.meeds.portal.navigation.model.SidebarItem;
import io.meeds.social.translation.service.TranslationService;

/**
 * The address a menu entry gets from a link page: the one stored on the page
 * when a link page may be saved with it, and none otherwise, since a page
 * saved before the rule holds whatever was typed.
 */
@RunWith(MockitoJUnitRunner.class)
public class PageSidebarPluginLinkTest {

  private static final SiteKey      SITE_KEY       = SiteKey.portal("contribute");

  private static final PageKey      PAGE_KEY       = new PageKey(SITE_KEY, "link");

  private static final long         NODE_ID        = 5L;

  private static final List<String> ACCEPTED_LINKS = List.of("https://meeds.io/team?x=1#top",
                                                             "HTTP://meeds.io",
                                                             "/portal/dw/home",
                                                             "/portal/dw/home#anchor",
                                                             "mailto:contact@meeds.io",
                                                             "MAILTO:contact@meeds.io",
                                                             "tel:+33123456789",
                                                             "Tel:+33123456789");

  private static final List<String> REFUSED_LINKS  = Arrays.asList("javascript:alert(1)",
                                                                   "JavaScript:alert(document.domain)",
                                                                   "JAVASCRIPT:alert(1)",
                                                                   " javascript:alert(1)",
                                                                   "\tjavascript:alert(1)",
                                                                   "\njavascript:alert(1)",
                                                                   "\u0001javascript:alert(1)",
                                                                   "java\tscript:alert(1)",
                                                                   "javascript://x%0aalert(1)",
                                                                   "javascript:alert(1)//mailto:a@b.c",
                                                                   "data:text/html,x",
                                                                   "vbscript:msgbox(1)",
                                                                   "file:///etc/passwd",
                                                                   "ftp://meeds.io/x",
                                                                   "sms:+33123456789",
                                                                   "www.meeds.io",
                                                                   "#anchor",
                                                                   "//evil.example/x",
                                                                   "/\\evil.example/x",
                                                                   " mailto:contact@meeds.io",
                                                                   "mailto:contact@meeds.io\n",
                                                                   "tel:+33\njavascript:alert(1)",
                                                                   "mailto:",
                                                                   "tel:",
                                                                   "https://meeds.io/a\"b",
                                                                   "/" + "a".repeat(2048),
                                                                   "tel:+33" + "1".repeat(2048),
                                                                   "",
                                                                   null);

  @Mock
  private NavigationService         navigationService;

  @Mock
  private LayoutService             layoutService;

  @Mock
  private TranslationService        translationService;

  @Mock
  private DescriptionService        descriptionService;

  @Mock
  private PortalConfig              portalConfig;

  @Mock
  private Page                      page;

  @InjectMocks
  private PageSidebarPlugin         pageSidebarPlugin;

  @Before
  public void setUp() throws Exception {
    NodeState state = new NodeState.Builder().label("link").icon("link-icon").pageRef(PAGE_KEY).target("NEW_TAB").build();
    NodeData node = new NodeData(null, String.valueOf(NODE_ID), SITE_KEY, "link", state, new String[0], "NEW_TAB", 0);
    lenient().when(navigationService.getNodeById(NODE_ID)).thenReturn(node);
    lenient().when(layoutService.getPortalConfig(SITE_KEY)).thenReturn(portalConfig);
    lenient().when(layoutService.getPortalConfig(1L)).thenReturn(portalConfig);
    lenient().when(portalConfig.getStorageId()).thenReturn("portal_1");
    lenient().when(portalConfig.getLabel()).thenReturn("Contribute");
    lenient().when(layoutService.getPage(PAGE_KEY)).thenReturn(page);
    lenient().when(page.getType()).thenReturn(PageType.LINK.name());
  }

  @Test
  public void linkOfAcceptedAddressIsTheUrlOfTheEntry() {
    for (String link : ACCEPTED_LINKS) {
      when(page.getLink()).thenReturn(link);
      SidebarItem item = resolve();
      assertEquals(link, link, item.getUrl());
      assertEquals(link, "NEW_TAB", item.getTarget());
      assertEquals(link, "link", item.getName());
    }
  }

  @Test
  public void linkOfRefusedAddressGivesTheEntryNoUrl() {
    for (String link : REFUSED_LINKS) {
      when(page.getLink()).thenReturn(link);
      SidebarItem item = resolve();
      assertNull(String.valueOf(link), item.getUrl());
      assertEquals(String.valueOf(link), "link", item.getName());
    }
  }

  private SidebarItem resolve() {
    SidebarItem item = new SidebarItem(SidebarItemType.PAGE);
    item.setProperties(Map.of(NODE_ID_PROP_NAME, String.valueOf(NODE_ID)));
    return pageSidebarPlugin.resolveProperties(item, "root", Locale.ENGLISH);
  }

}
