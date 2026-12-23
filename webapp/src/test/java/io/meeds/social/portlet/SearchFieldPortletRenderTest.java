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
package io.meeds.social.portlet;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import javax.portlet.PortletConfig;
import javax.portlet.PortletContext;
import javax.portlet.PortletPreferences;
import javax.portlet.PortletRequestDispatcher;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.search.SearchService;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * A render of the Search block through CMSPortlet's doView: the hooks of a
 * window's first display run once, before its name is recorded, and never
 * rename a window
 */
@ExtendWith(MockitoExtension.class)
class SearchFieldPortletRenderTest {

  private static final String               TYPE           = "searchField";

  private static final String               ALLOW_HIDING   = "{\"allowHiding\": true}";

  private final SearchFieldPortlet          portlet        = new SearchFieldPortlet();

  @Mock
  private CMSService                        cmsService;

  @Mock
  private WindowKindService                 windowKindService;

  @Mock
  private HiddenApplicationService          hiddenApplicationService;

  @Mock
  private SearchService                     searchService;

  @Mock
  private SpaceService                      spaceService;

  @Mock
  private LayoutService                     layoutService;

  @Mock
  private PortletConfig                     config;

  @Mock
  private PortletContext                    portletContext;

  @Mock
  private PortletRequestDispatcher          dispatcher;

  @Mock
  private RenderRequest                     request;

  @Mock
  private RenderResponse                    response;

  @Mock
  private PortletPreferences                preferences;

  @Mock
  private UIPortlet                         window;

  @Mock
  private UIPage                            page;

  private MockedStatic<CommonsUtils>        commonsUtils;

  private MockedStatic<ExoContainerContext> containerContext;

  private MockedStatic<UIPortlet>           uiPortlet;

  private MockedStatic<Util>                portalUtil;

  private MockedStatic<SpaceUtils>          spaceUtils;

  private MockedStatic<Utils>               socialUtils;

  @BeforeEach
  void setUp() throws Exception {
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(HiddenApplicationService.class)).thenReturn(hiddenApplicationService);
    commonsUtils.when(() -> CommonsUtils.getService(SearchService.class)).thenReturn(searchService);
    commonsUtils.when(() -> CommonsUtils.getService(SpaceService.class)).thenReturn(spaceService);
    commonsUtils.when(() -> CommonsUtils.getService(LayoutService.class)).thenReturn(layoutService);
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    containerContext.when(() -> ExoContainerContext.getService(WindowKindService.class)).thenReturn(windowKindService);
    containerContext.when(() -> ExoContainerContext.getService(LayoutService.class)).thenReturn(layoutService);
    uiPortlet = mockStatic(UIPortlet.class);
    uiPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(window);
    portalUtil = mockStatic(Util.class);
    portalUtil.when(Util::getUIPage).thenReturn(page);
    spaceUtils = mockStatic(SpaceUtils.class);
    socialUtils = mockStatic(Utils.class);
    socialUtils.when(Utils::getViewerIdentityId).thenReturn("1");
    lenient().when(page.getPageId()).thenReturn("portal::foo::home");
    lenient().when(window.getStorageId()).thenReturn("12");
    lenient().when(request.getPreferences()).thenReturn(preferences);
    lenient().when(request.getRemoteUser()).thenReturn("mary");
    ConversationState.setCurrent(new ConversationState(new Identity("mary")));
    when(config.getInitParameter("content-type")).thenReturn(TYPE);
    when(config.getInitParameter("portlet-view-dispatched-file-path")).thenReturn("/view.jsp");
    lenient().when(config.getPortletContext()).thenReturn(portletContext);
    lenient().when(portletContext.getRequestDispatcher("/view.jsp")).thenReturn(dispatcher);
    portlet.init(config);
  }

  @AfterEach
  void tearDown() {
    ConversationState.setCurrent(null);
    socialUtils.close();
    spaceUtils.close();
    portalUtil.close();
    uiPortlet.close();
    containerContext.close();
    commonsUtils.close();
  }

  /** Once its name is recorded, a render writes nothing, whatever its settings carry */
  @Test
  void shouldWriteNothingAtTheRenderOfAWindowWhoseNameIsRecorded() throws Exception {
    String name = givenTheWindowNamed(ALLOW_HIDING);
    when(cmsService.isSettingNameExists(TYPE, name)).thenReturn(true);

    portlet.doView(request, response);
    portlet.doView(request, response);

    verify(dispatcher, times(2)).include(request, response);
    verify(request, times(2)).setAttribute("settingName", name);
    verify(cmsService, never()).saveSettingName(anyString(), anyString(), any(), anyLong(), anyLong());
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean());
    verifyNoWindowWrite();
  }

  /** A named window rendered for the first time is recorded under its own name, never renamed */
  @Test
  void shouldRecordANamedWindowUnderItsOwnName() throws Exception {
    String name = givenTheWindowNamed(null);

    portlet.doView(request, response);

    verify(cmsService).saveSettingName(eq(TYPE), eq(name), any(), anyLong(), anyLong());
    verify(request).setAttribute("settingName", name);
    verifyNoWindowWrite();
  }

  /** A seed that fails records no name, so that the next render seeds again */
  @Test
  void shouldSeedAgainAtTheRenderAfterAFailedSeed() throws Exception {
    when(window.getStorageId()).thenReturn(null);
    String name = givenTheWindowNamed(ALLOW_HIDING);
    doThrow(new IllegalStateException("seed refused")).doNothing()
                                                      .when(hiddenApplicationService)
                                                      .setHideAllowed(TYPE, name, true);

    assertThrows(IllegalStateException.class, () -> portlet.doView(request, response));
    verify(cmsService, never()).saveSettingName(anyString(), anyString(), any(), anyLong(), anyLong());

    portlet.doView(request, response);

    verify(hiddenApplicationService, times(2)).setHideAllowed(TYPE, name, true);
    verify(cmsService).saveSettingName(eq(TYPE), eq(name), any(), anyLong(), anyLong());
  }

  /** The users' choices are kept by name: a window renamed in its configuration starts with none */
  @Test
  void shouldStartWithNoChoiceWhenRenamedInItsConfiguration() throws Exception {
    String former = "Untitled-12-" + UUID.randomUUID();
    lenient().when(hiddenApplicationService.isHidden(TYPE, former, "mary")).thenReturn(true);
    String name = givenTheWindowNamed(ALLOW_HIDING);
    when(cmsService.isSettingNameExists(TYPE, name)).thenReturn(true);
    when(hiddenApplicationService.isHideAllowed(TYPE, name)).thenReturn(true);
    when(hiddenApplicationService.canView(TYPE, name, "mary")).thenReturn(true);

    portlet.doView(request, response);

    verify(request).setAttribute("allowHiding", true);
    verify(request).setAttribute("hidden", false);
  }

  private String givenTheWindowNamed(String settings) {
    String name = "Untitled-12-" + UUID.randomUUID();
    when(preferences.getValue("name", null)).thenReturn(name);
    lenient().when(preferences.getValue("settings", null)).thenReturn(settings);
    return name;
  }

  private void verifyNoWindowWrite() {
    verify(layoutService, never()).getApplicationModel(any());
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

}
