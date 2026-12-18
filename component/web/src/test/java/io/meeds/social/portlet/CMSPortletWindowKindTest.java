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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.ReadOnlyException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.portal.UIPortal;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CMSPortletWindowKindTest {

  private static final String               TYPE       = "testContent";

  private static final String               STORAGE_ID = "12";

  private static final String               PAGE       = "portal::dw::home";

  private static final String               SECTION    = "portal::global::section_draft_7_mary";

  private static final SiteKey              SITE       = SiteKey.portal("dw");

  private final Map<String, String>         saved      = new HashMap<>();

  private final CMSPortlet                  portlet    = new CMSPortlet() {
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
    portlet.contentType = TYPE;
  }

  @AfterEach
  void tearDown() {
    utils.close();
    portalUtil.close();
    currentPortlet.close();
    containerContext.close();
  }

  @Test
  void shouldTellTheKindOfAWindowByWhereItIsPlaced() {
    assertEquals(WindowKind.SHARED_LAYOUT, portlet.getWindowKind(uiPortlet));

    when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
    assertEquals(WindowKind.SITE_LAYOUT, portlet.getWindowKind(uiPortlet));

    when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(PAGE);
    assertEquals(WindowKind.PAGE, portlet.getWindowKind(uiPortlet));

    when(uiPage.getPageId()).thenReturn(SECTION);
    when(windowKindService.getSectionTemplateId(SECTION)).thenReturn(7L);
    assertEquals(WindowKind.SECTION_TEMPLATE_DRAFT, portlet.getWindowKind(uiPortlet));
  }

  @Test
  void shouldGenerateANameMarkedForTheKindThatNoSettingHolds() {
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.SHARED_LAYOUT)).thenReturn("taken", "Untitled-12-shared-a");
    when(cmsService.isSettingNameExists(TYPE, "taken")).thenReturn(true);
    assertEquals("Untitled-12-shared-a", portlet.generateKindSettingName(uiPortlet));

    when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(SECTION);
    when(windowKindService.getSectionTemplateId(SECTION)).thenReturn(7L);
    when(windowKindService.generateSectionTemplateDraftSettingName(STORAGE_ID, 7L)).thenReturn("Untitled-12-sdraft-7-a");
    assertEquals("Untitled-12-sdraft-7-a", portlet.generateKindSettingName(uiPortlet));
  }

  @Test
  void shouldGiveThePageReferenceTheSettingRecordsForEachKind() {
    when(windowKindService.getSettingPageReference("name", PAGE, SITE)).thenReturn("portal::dw::stream");
    assertEquals("portal::dw::stream", portlet.getKindPageReference("name", PAGE, null));
    assertEquals(WindowKindService.SHARED_LAYOUT_REFERENCE, portlet.getKindPageReference("name", PAGE, uiPortlet));

    when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    when(uiPage.getPageId()).thenReturn(SECTION);
    when(windowKindService.getSectionTemplateId(SECTION)).thenReturn(7L);
    assertEquals(SECTION, portlet.getKindPageReference("name", "portal::global::section", uiPortlet));
  }

  @Test
  void shouldGiveTheSiteWhoseLayoutHoldsTheSiteLayoutWindows() {
    assertEquals(SITE, portlet.getLayoutSiteKey());

    PortalConfig displayed = mock(PortalConfig.class);
    when(displayed.isDisplayed()).thenReturn(true);
    when(requestContext.getPortalConfig()).thenReturn(displayed);
    when(requestContext.getMetaPortal()).thenReturn("dw");
    assertEquals(SiteKey.portal("dw"), portlet.getLayoutSiteKey());

    portalUtil.when(Util::getPortalRequestContext).thenReturn(null);
    assertNull(portlet.getLayoutSiteKey());
    assertFalse(portlet.isDraftSite());
  }

  @Test
  void shouldFindTheLiveSiteBehindADraftSite() {
    assertEquals(SiteKey.portal("my_site"), CMSPortlet.getLiveSiteKey(new SiteKey(SiteType.DRAFT, "portal_my_site_draft_mary")));
    assertEquals(SITE, CMSPortlet.getLiveSiteKey(SITE));
    SiteKey noMarker = new SiteKey(SiteType.DRAFT, "nodraftmarker");
    assertEquals(noMarker, CMSPortlet.getLiveSiteKey(noMarker));
    SiteKey unknownType = new SiteKey(SiteType.DRAFT, "unknown_site_draft_mary");
    assertEquals(unknownType, CMSPortlet.getLiveSiteKey(unknownType));
    SiteKey draftOfDraft = new SiteKey(SiteType.DRAFT, "draft_site_draft_mary");
    assertEquals(draftOfDraft, CMSPortlet.getLiveSiteKey(draftOfDraft));
    assertNull(CMSPortlet.getLiveSiteKey(null));
  }

  @Test
  void shouldGiveAWindowItsOwnNameWhenItCarriesAnotherWindowsName() throws Exception {
    preparePageWindow("Untitled-99-other", PAGE + "_draft_mary");
    UIPortlet other = mock(UIPortlet.class);
    Portlet otherPreferences = mock(Portlet.class);
    when(other.getStorageId()).thenReturn("13");
    when(other.getPreferences()).thenReturn(otherPreferences);
    when(otherPreferences.getValue(CMSPortlet.NAME)).thenReturn("Untitled-13-a");
    UIPortlet unreadable = mock(UIPortlet.class);
    when(unreadable.getStorageId()).thenReturn("14");
    when(unreadable.getPreferences()).thenThrow(new IllegalStateException("unreadable"));
    addWindows(uiPage, uiPortlet, other, unreadable);
    when(windowKindService.getSettingPageReference("Untitled-99-other", PAGE, SITE)).thenReturn(PAGE);
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.PAGE)).thenReturn("Untitled-12-own");
    when(windowKindService.keepsSettingName(eq(TYPE),
                                            eq("Untitled-99-other"),
                                            eq(STORAGE_ID),
                                            eq(WindowKind.PAGE),
                                            eq(PAGE),
                                            any())).thenAnswer(invocation -> {
                                              Supplier<Collection<String>> others = invocation.getArgument(5);
                                              return others.get().contains(invocation.getArgument(1));
                                            });

    portlet.checkSettingName(preferences);

    assertEquals("Untitled-12-own", saved.get(CMSPortlet.NAME));
    verify(preferences).setValue(CMSPortlet.NAME, "Untitled-12-own");
  }

  @Test
  void shouldReadTheOtherWindowsOfTheSiteForASiteLayoutWindow() throws Exception {
    when(preferences.getValue(CMSPortlet.NAME, null)).thenReturn("Untitled-12-site-a");
    portalUtil.when(Util::getUIPage).thenReturn(uiPage);
    portalUtil.when(Util::getUIPortal).thenReturn(uiPortal);
    when(uiPage.getPageId()).thenReturn(PAGE);
    when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
    UIPortlet siteWindow = mock(UIPortlet.class);
    Portlet sitePreferences = mock(Portlet.class);
    when(siteWindow.getStorageId()).thenReturn("20");
    when(siteWindow.getPreferences()).thenReturn(sitePreferences);
    when(sitePreferences.getValue(CMSPortlet.NAME)).thenReturn("Untitled-12-site-a");
    addWindows(uiPortal, siteWindow);
    when(windowKindService.getSettingPageReference("Untitled-12-site-a", PAGE, SITE)).thenReturn(PAGE);
    ArgumentCaptor<Supplier<Collection<String>>> others = captor();
    when(windowKindService.keepsSettingName(eq(TYPE),
                                            eq("Untitled-12-site-a"),
                                            eq(STORAGE_ID),
                                            eq(WindowKind.SITE_LAYOUT),
                                            eq(PAGE),
                                            others.capture())).thenReturn(true);

    portlet.checkSettingName(preferences);

    assertEquals(List.of("Untitled-12-site-a"), others.getValue().get());
    assertTrue(saved.isEmpty());
  }

  @Test
  void shouldFailWhenTheNewNameCantBeSetOnThePreferences() throws Exception {
    preparePageWindow("Untitled-99-other", PAGE);
    when(windowKindService.getSettingPageReference(anyString(), anyString(), any())).thenReturn(PAGE);
    when(windowKindService.keepsSettingName(any(), any(), any(), any(), any(), any())).thenReturn(false);
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.PAGE)).thenReturn("Untitled-12-own");
    doAnswer(invocation -> {
      throw new ReadOnlyException("read only");
    }).when(preferences).setValue(CMSPortlet.NAME, "Untitled-12-own");

    assertThrows(PortletException.class, () -> portlet.checkSettingName(preferences));
  }

  @Test
  void shouldNeverRenameOnADraftSiteNorWithoutName() throws Exception {
    portlet.checkSettingName(preferences);

    preparePageWindow("Untitled-99-other", PAGE);
    when(requestContext.isDraftSite()).thenReturn(true);
    portlet.checkSettingName(preferences);

    assertTrue(saved.isEmpty());
    verify(windowKindService, never()).keepsSettingName(any(), any(), any(), any(), any(), any());
  }

  @Test
  void shouldDuplicateASettingUnderThePageOfTheCurrentOne() throws Exception {
    assertThrows(IllegalStateException.class, () -> portlet.duplicateSetting("missing"));

    CMSSetting setting = mock(CMSSetting.class);
    when(setting.getPageReference()).thenReturn(PAGE);
    when(setting.getSpaceId()).thenReturn(5L);
    when(cmsService.getSetting(TYPE, "current")).thenReturn(setting);

    String duplicate = portlet.duplicateSetting("current");

    assertTrue(duplicate.startsWith("Untitled-" + STORAGE_ID + "-"));
    verify(cmsService).saveSettingName(TYPE, duplicate, PAGE, 5L, 1L);
  }

  @Test
  void shouldFailClearlyWithoutTheWindowKindService() {
    containerContext.when(() -> ExoContainerContext.getService(WindowKindService.class)).thenReturn(null);
    CMSPortlet bare = new CMSPortlet();

    assertThrows(NullPointerException.class, bare::getWindowKindService);
  }

  private void preparePageWindow(String name, String pageId) {
    when(preferences.getValue(CMSPortlet.NAME, null)).thenReturn(name);
    portalUtil.when(Util::getUIPage).thenReturn(uiPage);
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    lenient().when(uiPage.getPageId()).thenReturn(pageId);
  }

  @SuppressWarnings("unchecked")
  private void addWindows(Object container, UIPortlet... windows) {
    doAnswer(invocation -> {
      List<UIPortlet> list = invocation.getArgument(0);
      list.addAll(List.of(windows));
      return list;
    }).when(container instanceof UIPage page ? page : (UIPortal) container).findComponentOfType(any(List.class), eq(UIPortlet.class));
  }

  @SuppressWarnings({ "unchecked", "rawtypes" })
  private static ArgumentCaptor<Supplier<Collection<String>>> captor() {
    return (ArgumentCaptor) ArgumentCaptor.forClass(Supplier.class);
  }

}
