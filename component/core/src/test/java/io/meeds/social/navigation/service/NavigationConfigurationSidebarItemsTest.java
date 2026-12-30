/*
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
package io.meeds.social.navigation.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.test.util.ReflectionTestUtils;

import io.meeds.portal.navigation.constant.SidebarItemType;
import io.meeds.portal.navigation.constant.SidebarMode;
import io.meeds.portal.navigation.model.NavigationConfiguration;
import io.meeds.portal.navigation.model.SidebarConfiguration;
import io.meeds.portal.navigation.model.SidebarItem;
import io.meeds.portal.navigation.model.TopbarConfiguration;
import io.meeds.social.navigation.plugin.SidebarPlugin;
import io.meeds.social.navigation.storage.NavigationConfigurationStorage;

@RunWith(MockitoJUnitRunner.class)
public class NavigationConfigurationSidebarItemsTest {

  private static final String                USER          = "john";

  private static final String                HIDDEN        = "hidden";

  @Mock
  private NavigationConfigurationStorage     storage;

  private NavigationConfigurationServiceImpl service;

  private TopbarConfiguration                topbar        = new TopbarConfiguration();

  private List<String>                       checkedItems  = new ArrayList<>();

  private List<String>                       resolvedItems = new ArrayList<>();

  @Before
  public void setUp() {
    service = new NavigationConfigurationServiceImpl();
    ReflectionTestUtils.setField(service, "navigationConfigurationStorage", storage);
    ReflectionTestUtils.setField(service,
                                 "menuPlugins",
                                 Arrays.stream(SidebarItemType.values()).<SidebarPlugin> map(TestSidebarPlugin::new).toList());
    service.setDefaultTopbarApplications(new ArrayList<>());
  }

  @Test
  public void theItemsAreResolvedOneByOne() {
    setItems(item(SidebarItemType.SITE, HIDDEN),
             item(SidebarItemType.LINK, "link"),
             item(SidebarItemType.SPACE_TEMPLATE, "template"));

    assertEquals("link/john/fr", service.getSidebarItems(USER, Locale.FRENCH).findFirst().orElseThrow().getName());
    assertEquals("The items after the retrieved one aren't checked", List.of(HIDDEN, "link"), checkedItems);
    assertEquals("Neither the items that the user doesn't see nor the ones after the retrieved one are resolved",
                 List.of("link"),
                 resolvedItems);
  }

  @Test
  public void onlyTheItemsOfTheGivenTypesAreCheckedAndResolved() {
    setItems(item(SidebarItemType.SPACE_TEMPLATE, "template"),
             item(SidebarItemType.SITE, "site"),
             item(SidebarItemType.PAGE, "page"),
             item(SidebarItemType.SITE, HIDDEN));

    assertEquals(List.of("site/john/en"),
                 names(service.getSidebarItems(USER, Locale.ENGLISH, SidebarItemType.SITE).toList()));
    assertEquals(List.of("site", HIDDEN), checkedItems);
    assertEquals(List.of("site"), resolvedItems);

    assertEquals(List.of("template/john/en", "page/john/en"),
                 names(service.getSidebarItems(USER, Locale.ENGLISH, SidebarItemType.PAGE, SidebarItemType.SPACE_TEMPLATE)
                              .toList()));
  }

  @Test
  public void theItemsAreTheOnesOfTheSidebarConfiguration() {
    setItems(item(SidebarItemType.SITE, "site"),
             item(SidebarItemType.SEPARATOR, "separator"),
             item(SidebarItemType.LINK, HIDDEN),
             item(SidebarItemType.SPACES, "spaces"));

    List<SidebarItem> items = service.getSidebarConfiguration(USER, Locale.ENGLISH).getItems();
    assertEquals(List.of("site/john/en", "separator/john/en", "spaces/john/en"), names(items));
    assertEquals(items, service.getSidebarItems(USER, Locale.ENGLISH).toList());
  }

  @Test
  public void theTopbarAndTheUnresolvedConfigurationResolveNoItem() {
    setItems(item(SidebarItemType.SITE, "site"), item(SidebarItemType.LINK, HIDDEN));

    assertSame(topbar, service.getTopbarConfiguration(USER, Locale.ENGLISH));
    assertEquals(List.of("site", HIDDEN), names(service.getConfiguration().getSidebar().getItems()));
    assertTrue(checkedItems.isEmpty());
    assertTrue(resolvedItems.isEmpty());
  }

  @Test
  public void thereIsNoItemBeforeTheConfigurationIsStored() {
    assertEquals(0L, service.getSidebarItems(USER, Locale.ENGLISH).count());
    assertNull(service.getConfiguration(USER, Locale.ENGLISH, true));
  }

  private void setItems(SidebarItem... items) {
    // as the storage does, each read gets its own copy
    when(storage.getConfiguration(any())).thenAnswer(invocation -> {
      SidebarConfiguration sidebar = new SidebarConfiguration();
      sidebar.setDefaultMode(SidebarMode.ICON);
      sidebar.setAllowedModes(List.of(SidebarMode.ICON));
      sidebar.setItems(Arrays.stream(items).map(SidebarItem::clone).toList());
      return new NavigationConfiguration(topbar, sidebar);
    });
  }

  private SidebarItem item(SidebarItemType type, String name) {
    SidebarItem item = new SidebarItem(type);
    item.setName(name);
    return item;
  }

  private List<String> names(List<SidebarItem> items) {
    return items.stream().map(SidebarItem::getName).toList();
  }

  private class TestSidebarPlugin implements SidebarPlugin {

    private final SidebarItemType type;

    TestSidebarPlugin(SidebarItemType type) {
      this.type = type;
    }

    @Override
    public SidebarItemType getType() {
      return type;
    }

    @Override
    public boolean itemExists(SidebarItem item, String username) {
      checkedItems.add(item.getName());
      return !HIDDEN.equals(item.getName());
    }

    @Override
    public SidebarItem resolveProperties(SidebarItem item, String username, Locale locale) {
      resolvedItems.add(item.getName());
      item.setName(item.getName() + "/" + username + "/" + locale);
      return item;
    }

  }

}
