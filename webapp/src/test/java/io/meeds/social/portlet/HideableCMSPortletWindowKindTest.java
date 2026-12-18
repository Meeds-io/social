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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import javax.portlet.PortletPreferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.portal.UIPortal;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.model.WindowKind;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;

@ExtendWith(MockitoExtension.class)
class HideableCMSPortletWindowKindTest {

  private static final String               TYPE        = "welcomeMessage";

  private static final String               NAME        = "Untitled-12-site-window";

  private static final String               STORAGE_ID  = "12";

  private static final String               PAGE        = "portal::dw::home";

  private static final String               SHARED      = WindowKindService.SHARED_LAYOUT_REFERENCE;

  private static final String               SECTION     = "portal::global::section_draft_7_mary";

  private static final SiteKey              SITE        = SiteKey.portal("dw");

  private final Map<String, String>         saved       = new HashMap<>();

  private final WelcomeMessagePortlet       portlet     = new WelcomeMessagePortlet() {
                                                          @Override
                                                          protected void savePreference(String name, String value) {
                                                            saved.put(name, value);
                                                          }
                                                        };

  @Mock
  private PortletPreferences                preferences;

  @Mock
  private CMSService                        cmsService;

  @Mock
  private WindowKindService                 windowKindService;

  @Mock
  private UIPortlet                         uiPortlet;

  @Mock
  private UIPage                            uiPage;

  @Mock
  private UIPortal                          uiPortal;

  @Mock
  private PortalRequestContext              requestContext;

  private MockedStatic<ExoContainerContext> containerContext;

  private MockedStatic<UIPortlet>           currentPortlet;

  private MockedStatic<Util>                portalUtil;

  private MockedStatic<Utils>               utils;

  @BeforeEach
  void setUp() {
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    containerContext.when(() -> ExoContainerContext.getService(WindowKindService.class)).thenReturn(windowKindService);
    currentPortlet = mockStatic(UIPortlet.class);
    currentPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(uiPortlet);
    portalUtil = mockStatic(Util.class);
    portalUtil.when(Util::getPortalRequestContext).thenReturn(requestContext);
    utils = mockStatic(Utils.class);
    utils.when(Utils::getViewerIdentityId).thenReturn("1");
    lenient().when(uiPortlet.getStorageId()).thenReturn(STORAGE_ID);
    lenient().when(requestContext.getPortalConfig()).thenReturn(new PortalConfig());
    lenient().when(requestContext.getSiteKey()).thenReturn(SITE);
    lenient().when(windowKindService.getSettingPageReference(anyString(), anyString(), any()))
             .thenAnswer(invocation -> invocation.getArgument(1));
  }

  @AfterEach
  void tearDown() {
    utils.close();
    portalUtil.close();
    currentPortlet.close();
    containerContext.close();
  }

  @Test
  void shouldAskTheRightOfTheWindowsKindForTheCurrentUser() {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    portlet.contentType = TYPE;

    assertTrue(portlet.canEdit(NAME, new Identity("mary")));
    assertFalse(portlet.canEdit(NAME, new Identity("john")));
    assertFalse(portlet.canEdit(NAME, null));
  }

  @Test
  void shouldRecordTheSharedReferenceAndThePlatformContextForASharedLayoutWindow() throws Exception {
    portlet.contentType = TYPE;
    when(windowKindService.getContextSpaceId(NAME, SHARED)).thenReturn(0L);

    portlet.saveSettingName(NAME, PAGE, 5);

    verify(cmsService).saveSettingName(TYPE, NAME, SHARED, 0, 1);
  }

  @Test
  void shouldRecordTheLayoutSiteForASiteLayoutWindow() throws Exception {
    portlet.contentType = TYPE;
    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
    when(windowKindService.getSettingPageReference(NAME, PAGE, SITE)).thenReturn("portal::dw::stream");
    when(windowKindService.getContextSpaceId(NAME, "portal::dw::stream")).thenReturn(3L);

    portlet.saveSettingName(NAME, PAGE, 5);

    verify(cmsService).saveSettingName(TYPE, NAME, "portal::dw::stream", 3, 1);
  }

  @Test
  void shouldRecordTheDraftPageItselfForASectionTemplateDraftWindow() throws Exception {
    portlet.contentType = TYPE;
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(SECTION);
    when(windowKindService.getSectionTemplateId(SECTION)).thenReturn(7L);

    portlet.saveSettingName(NAME, "portal::global::section", 5);

    verify(cmsService).saveSettingName(TYPE, NAME, SECTION, 0, 1);
  }

  @Test
  void shouldRecordThePageForAPageWindow() throws Exception {
    portlet.contentType = TYPE;
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(PAGE);
    when(windowKindService.getContextSpaceId(NAME, PAGE)).thenReturn(5L);

    portlet.saveSettingName(NAME, PAGE, 9);

    verify(cmsService).saveSettingName(TYPE, NAME, PAGE, 5, 1);
  }

  @Test
  void shouldMarkTheNameOfANewWindowForItsKind() {
    portlet.contentType = TYPE;
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.SHARED_LAYOUT)).thenReturn("Untitled-12-shared-a");
    assertEquals("Untitled-12-shared-a", portlet.generateRandomId());

    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.SITE_LAYOUT)).thenReturn("Untitled-12-site-a");
    assertEquals("Untitled-12-site-a", portlet.generateRandomId());

    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(PAGE);
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.PAGE)).thenReturn("Untitled-12-a");
    assertEquals("Untitled-12-a", portlet.generateRandomId());

    when(uiPage.getPageId()).thenReturn(SECTION);
    when(windowKindService.getSectionTemplateId(SECTION)).thenReturn(7L);
    when(windowKindService.generateSectionTemplateDraftSettingName(STORAGE_ID, 7L)).thenReturn("Untitled-12-sdraft-7-a");
    assertEquals("Untitled-12-sdraft-7-a", portlet.generateRandomId());
  }

  @Test
  void shouldNameAWindowWithoutStorageIdAsAPageWindow() {
    portlet.contentType = TYPE;
    when(uiPortlet.getStorageId()).thenReturn("");

    assertTrue(portlet.generateRandomId().startsWith("Untitled--"));
  }

  @Test
  void shouldGiveAWindowItsOwnNameWhenItCarriesAnotherWindowsName() throws Exception {
    portlet.contentType = TYPE;
    preparePageWindow("Untitled-99-other");
    when(windowKindService.keepsSettingName(any(), any(), any(), any(), any(), any())).thenReturn(false);
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.PAGE)).thenReturn("Untitled-12-own");

    portlet.checkSettingName(preferences);

    assertEquals("Untitled-12-own", saved.get(CMSPortlet.NAME));
    verify(preferences).setValue(CMSPortlet.NAME, "Untitled-12-own");
  }

  @Test
  void shouldKeepTheNameOfItsOwnWindow() throws Exception {
    portlet.contentType = TYPE;
    preparePageWindow(NAME);
    when(windowKindService.keepsSettingName(any(), any(), any(), any(), any(), any())).thenReturn(true);

    portlet.checkSettingName(preferences);

    assertTrue(saved.isEmpty());
    verify(preferences, never()).setValue(any(), any());
  }

  @Test
  void shouldNeitherRenameNorAllowEditOnADraftSite() throws Exception {
    portlet.contentType = TYPE;
    preparePageWindow("Untitled-99-other");
    when(requestContext.isDraftSite()).thenReturn(true);
    lenient().when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);

    portlet.checkSettingName(preferences);

    assertTrue(saved.isEmpty());
    verify(windowKindService, never()).keepsSettingName(any(), any(), any(), any(), any(), any());
    assertFalse(portlet.canEdit(NAME, new Identity("mary")));
  }

  @Test
  void shouldRecordTheLiveSiteForAWindowFirstRenderedInItsDraft() throws Exception {
    portlet.contentType = TYPE;
    SiteKey draft = new SiteKey(SiteType.DRAFT, "group_/spaces/team_draft_mary");
    SiteKey live = SiteKey.group("/spaces/team");
    lenient().when(requestContext.getSiteKey()).thenReturn(draft);
    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
    when(windowKindService.getSettingPageReference(NAME, PAGE, live)).thenReturn("group::/spaces/team::home");

    portlet.saveSettingName(NAME, PAGE, 5);

    verify(cmsService).saveSettingName(TYPE, NAME, "group::/spaces/team::home", 0, 1);
  }

  @Test
  void shouldFindTheLiveSiteBehindADraftSite() {
    assertEquals(SiteKey.portal("my_site"), CMSPortlet.getLiveSiteKey(new SiteKey(SiteType.DRAFT, "portal_my_site_draft_mary")));
    assertEquals(SITE, CMSPortlet.getLiveSiteKey(SITE));
    SiteKey odd = new SiteKey(SiteType.DRAFT, "nodraftmarker");
    assertEquals(odd, CMSPortlet.getLiveSiteKey(odd));
    assertEquals(null, CMSPortlet.getLiveSiteKey(null));
  }

  private void preparePageWindow(String name) {
    when(preferences.getValue(CMSPortlet.NAME, null)).thenReturn(name);
    portalUtil.when(Util::getUIPage).thenReturn(uiPage);
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    lenient().when(uiPage.getPageId()).thenReturn(PAGE);
  }

}
