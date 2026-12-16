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
package io.meeds.social.portlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.service.CMSService;
import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.util.JsonUtils;

@ExtendWith(MockitoExtension.class)
class SearchFieldPortletTest {

  private static final String               TYPE     = "searchField";

  private static final String               NAME     = "window";

  private static final String               SETTINGS = "{\"spaceIds\": [12], \"contentTypes\": [\"notes\"]}";

  private final Identity                    identity = new Identity("mary");

  private final SearchFieldPortlet          portlet  = new SearchFieldPortlet();

  @Mock
  private CMSService                        cmsService;

  @Mock
  private SpaceService                      spaceService;

  @Mock
  private Space                             space;

  @Mock
  private PortletConfig                     config;

  @Mock
  private ActionRequest                     request;

  @Mock
  private ActionResponse                    response;

  @Mock
  private PortletPreferences                preferences;

  private MockedStatic<CommonsUtils>        commonsUtils;

  private MockedStatic<ExoContainerContext> containerContext;

  @BeforeEach
  void setUp() throws PortletException {
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(SpaceService.class)).thenReturn(spaceService);
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    ConversationState.setCurrent(new ConversationState(identity));
    when(config.getInitParameter("content-type")).thenReturn(TYPE);
    lenient().when(request.getPreferences()).thenReturn(preferences);
    lenient().when(preferences.getValue("name", null)).thenReturn(NAME);
    when(config.getInitParameter("portlet-view-dispatched-file-path")).thenReturn("/view.jsp");
    portlet.init(config);
  }

  @AfterEach
  void tearDown() {
    ConversationState.setCurrent(null);
    containerContext.close();
    commonsUtils.close();
  }

  @Test
  void shouldSaveTheSettings() throws Exception {
    when(cmsService.hasEditPermission(identity, TYPE, NAME)).thenReturn(true);
    when(request.getParameter("settings")).thenReturn(SETTINGS);

    portlet.processAction(request, response);

    verify(preferences).setValue("settings", JsonUtils.toJsonString(SearchFieldSettings.parse(SETTINGS)));
    verify(preferences).store();
  }

  @Test
  void shouldRefuseAUserWhoCannotEditTheWindow() throws Exception {
    lenient().when(request.getParameter("settings")).thenReturn(SETTINGS);

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    ConversationState.setCurrent(null);
    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).store();
  }

  @Test
  void shouldRefuseSettingsItCannotUseWhole() throws Exception {
    when(cmsService.hasEditPermission(identity, TYPE, NAME)).thenReturn(true);
    String spaceIds = IntStream.rangeClosed(1, 101).mapToObj(String::valueOf).collect(Collectors.joining(","));
    when(request.getParameter("settings")).thenReturn(null, "{not json", "{\"spaceIds\": [" + spaceIds + "]}");

    for (int i = 0; i < 3; i++) {
      assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    }
    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
  }

  @Test
  void shouldNameTheSelectedSpacesToTheirMembersOnly() {
    when(preferences.getValue("settings", null)).thenReturn(SETTINGS);
    when(spaceService.getSpaceById(12)).thenReturn(space);
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    when(space.getDisplayName()).thenReturn("Legal");

    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, "mary").contains("Legal"));
    assertFalse(SearchFieldPortlet.getSettingsJson(preferences, "john").contains("Legal"));
    assertFalse(SearchFieldPortlet.getSettingsJson(preferences, null).contains("Legal"));
  }

  @Test
  void shouldSearchEverywhereWhenTheStoredSettingsCannotBeRead() {
    when(preferences.getValue("settings", null)).thenReturn("{not json");

    JSONObject json = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, "mary"));
    assertEquals(0, json.getJSONObject("settings").getJSONArray("spaceIds").length());
    assertEquals(0, json.getJSONArray("spaces").length());
  }

}
