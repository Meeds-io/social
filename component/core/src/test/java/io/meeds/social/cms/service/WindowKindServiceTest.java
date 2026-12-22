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
package io.meeds.social.cms.service;

import static io.meeds.social.cms.service.WindowKindService.SHARED_LAYOUT_REFERENCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;

@RunWith(MockitoJUnitRunner.Silent.class)
public class WindowKindServiceTest {

  private static final String      SETTING_TYPE       = "testPortlet";

  private static final String      USERNAME           = "testuser";

  private static final String      PAGE_REFERENCE     = "group::/spaces/space1::home";

  private static final String      PAGE_NAME          = "Untitled-12-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String      SHARED_NAME        = "Untitled-12-shared-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String      SECTION_DRAFT_NAME = "Untitled-12-sdraft-7-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String      SITE_NAME          = "Untitled-12-site-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String      SECTION_DRAFT_PAGE = "portal::global::section_draft_7_testuser";

  @Mock
  private CMSService               cmsService;

  @Mock
  private UserACL                  userAcl;

  @Mock
  private SpaceService             spaceService;

  @Mock
  private LayoutService            layoutService;

  @Mock
  private PortalConfig             portalConfig;

  @Mock
  private UserPortalConfigService  portalConfigService;

  @InjectMocks
  private WindowKindServiceImpl    windowKindService;

  @Test
  public void canEditSettingsRefusesBlankNameAndGuest() {
    Identity identity = mockUser(true);
    when(cmsService.getSetting(eq(SETTING_TYPE), anyString())).thenReturn(setting(PAGE_NAME, PAGE_REFERENCE, 0));
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, null, USERNAME));
    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, " ", USERNAME));
    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, null));
    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, IdentityConstants.ANONIM));
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    verify(cmsService).hasEditPermission(identity, PAGE_REFERENCE, 0);
  }

  @Test
  public void canEditSettingsRefusesMissingSettingWhateverTheRole() {
    mockUser(true);
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    verify(cmsService, never()).hasEditPermission(any(Identity.class), anyString(), anyLong());
    verify(cmsService, never()).hasEditPermission(any(Identity.class), anyString(), anyString());
  }

  @Test
  public void canEditSettingsRefusesUnknownUser() {
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, PAGE_REFERENCE, 0));
    when(cmsService.hasEditPermission(any(), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
  }

  /**
   * A window rendered before its space was keyed on its page's site may have
   * recorded another space: fails the mutant reading the recorded space, where
   * the publishers and managers of a space would not edit a window of its page
   * first reached through a portal site's navigation, though they edit one
   * placed there today
   */
  @Test
  public void canEditSettingsTakesTheSpaceOfTheRecordedPageNotTheRecordedSpace() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, PAGE_REFERENCE, 0));
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(5L));
    when(cmsService.hasEditPermission(identity, PAGE_REFERENCE, 5)).thenReturn(true);

    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
  }

  @Test
  public void canEditSettingsOfPageWindowUsesPageContentRight() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, PAGE_REFERENCE, 3));
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(3L));

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    when(cmsService.hasEditPermission(identity, PAGE_REFERENCE, 3)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
  }

  /**
   * A window of a configured shared layout has no storage id, so no generated
   * name: fails the mutant telling a shared-layout window by its name only,
   * where the content managers, platform publishers included, would edit a
   * window every site renders
   */
  @Test
  public void canEditSettingsOfAConfiguredSharedLayoutWindowIsAdministratorOnly() {
    String configuredName = "shared-shortcuts";
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, configuredName)).thenReturn(setting(configuredName, SHARED_LAYOUT_REFERENCE, 0));
    lenient().when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, configuredName, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, configuredName, USERNAME));
  }

  @Test
  public void canEditSettingsOfSharedLayoutWindowIsAdministratorOnly() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, SHARED_NAME)).thenReturn(setting(SHARED_NAME, PAGE_REFERENCE, 0));
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SHARED_NAME, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SHARED_NAME, USERNAME));
  }

  /**
   * A shared-layout window's context is the platform's whatever space its
   * setting recorded, as its applications' audience is: fails the mutant
   * reading the recorded space, where a space's publishers would create an
   * application for every platform user
   */
  @Test
  public void canEditSettingsOfSharedMarkerIsAdministratorOnlyWhateverSpaceItsSettingRecorded() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, SHARED_NAME)).thenReturn(setting(SHARED_NAME, PAGE_REFERENCE, 3));
    lenient().when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SHARED_NAME, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SHARED_NAME, USERNAME));
  }

  /**
   * A CMS portlet marks no section-template draft window with
   * -sdraft- nor records its untruncated section_draft_ reference (spec
   * mechanism M2, D15): this pins the right of such a name; the cut reference
   * CMSPortlet records is pinned by
   * canEditSettingsOfWindowRecordedOnSectionTemplateDraftIsAdministratorOnly.
   */
  @Test
  public void canEditSettingsOfSectionTemplateDraftIsAdministratorOnly() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, SECTION_DRAFT_NAME)).thenReturn(setting(SECTION_DRAFT_NAME, SECTION_DRAFT_PAGE, 0));
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SECTION_DRAFT_NAME, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SECTION_DRAFT_NAME, USERNAME));
  }

  @Test
  public void canEditSettingsOfSectionDraftMarkerOutsideDraftUsesPageContentRight() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, SECTION_DRAFT_NAME)).thenReturn(setting(SECTION_DRAFT_NAME, PAGE_REFERENCE, 3));
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(3L));
    when(cmsService.hasEditPermission(identity, PAGE_REFERENCE, 3)).thenReturn(true);

    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SECTION_DRAFT_NAME, USERNAME));
  }

  /**
   * A CMS portlet#generateRandomId marks the name of a site-layout
   * window with -site- (spec mechanism M2, D13): this pins that name's right.
   */
  @Test
  public void canEditSettingsOfSiteLayoutWindowUsesSiteEditRight() {
    Identity identity = mockUser(false);
    when(cmsService.getSetting(SETTING_TYPE, SITE_NAME)).thenReturn(setting(SITE_NAME, PAGE_REFERENCE, 3));
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SITE_NAME, USERNAME));
    allowSiteEdit(SiteKey.group("/spaces/space1"), identity);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SITE_NAME, USERNAME));
  }

  @Test
  public void canEditSettingsOfSiteLayoutWindowWithUnparsablePageIsRefused() {
    mockUser(true);
    when(cmsService.getSetting(SETTING_TYPE, SITE_NAME)).thenReturn(setting(SITE_NAME, "not-a-page", 0));
    lenient().when(layoutService.getPortalConfig(any(SiteKey.class))).thenReturn(portalConfig);

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SITE_NAME, USERNAME));
  }

  @Test
  public void canEditSettingsMatchesMarkersAsPrefixOnly() {
    Identity identity = mockUser(false);
    String name = "Untitled-12-1b4e28ba-Untitled-3-shared-2fa1";
    when(cmsService.getSetting(SETTING_TYPE, name)).thenReturn(setting(name, PAGE_REFERENCE, 0));
    when(cmsService.hasEditPermission(identity, PAGE_REFERENCE, 0)).thenReturn(true);

    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, name, USERNAME));
    verify(userAcl, never()).isAdministrator(any());
  }

  @Test
  public void canEditSettingsOfWindowRecordedOnSectionTemplateDraftIsAdministratorOnly() {
    Identity identity = mockUser(false);
    when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);
    // CMSPortlet records a section-template draft page cut at _draft_
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, "portal::global::section", 0));
    when(cmsService.getSetting(SETTING_TYPE, SITE_NAME)).thenReturn(setting(SITE_NAME, SECTION_DRAFT_PAGE, 0));

    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    assertFalse(windowKindService.canEditSettings(SETTING_TYPE, SITE_NAME, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, SITE_NAME, USERNAME));
  }

  @Test
  public void canEditSettingsOfSectionPageOutsideGlobalSiteUsesPageContentRight() {
    Identity identity = mockUser(false);
    String otherPortalName = "Untitled-12-other-portal";
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, "portal::classic::section", 0));
    when(cmsService.getSetting(SETTING_TYPE, otherPortalName)).thenReturn(setting(otherPortalName,
                                                                                   "group::global::section_draft_7_testuser",
                                                                                   0));
    when(cmsService.hasEditPermission(identity, "portal::classic::section", 0)).thenReturn(true);
    when(cmsService.hasEditPermission(identity, "group::global::section_draft_7_testuser", 0)).thenReturn(true);

    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME));
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, otherPortalName, USERNAME));
    verify(userAcl, never()).isAdministrator(any());
  }

  @Test
  public void generateSettingNameMarksTheKindOfWindow() {
    String pageName = windowKindService.generateSettingName("12", WindowKind.PAGE);
    String siteName = windowKindService.generateSettingName("12", WindowKind.SITE_LAYOUT);
    String sharedName = windowKindService.generateSettingName("12", WindowKind.SHARED_LAYOUT);

    assertTrue(pageName.matches("^Untitled-12-[0-9a-f]{8}-[0-9a-f-]{27}$"), pageName);
    assertTrue(siteName.matches("^Untitled-12-site-[0-9a-f]{8}-[0-9a-f-]{27}$"), siteName);
    assertTrue(sharedName.matches("^Untitled-12-shared-[0-9a-f]{8}-[0-9a-f-]{27}$"), sharedName);
    assertNotEquals(pageName, windowKindService.generateSettingName("12", WindowKind.PAGE));
  }

  /**
   * A section-template draft window's name carries the template: fails the
   * mutants dropping the marker or the template id, by which the template's
   * earlier sessions and its deletion find the applications to delete
   */
  @Test
  public void generateSectionTemplateDraftSettingNameMarksTheTemplate() {
    String name = windowKindService.generateSectionTemplateDraftSettingName("12", 7L);

    assertTrue(name.matches("^Untitled-12-sdraft-7-[0-9a-f]{8}-[0-9a-f-]{27}$"), name);
    assertTrue(windowKindService.isSectionTemplateDraftName(name));
    assertEquals("12", windowKindService.getSectionTemplateDraftStorageId(name, 7L));
  }

  @Test
  public void getSectionTemplateIdReadsTheTemplateOfASectionTemplateDraftPageOnly() {
    assertEquals(7L, windowKindService.getSectionTemplateId("portal::global::section_draft_7_testuser"));
    assertEquals(7L, windowKindService.getSectionTemplateId("portal::global::section_draft_7_test_user.name"));
    assertEquals(0L, windowKindService.getSectionTemplateId("portal::global::section"));
    assertEquals(0L, windowKindService.getSectionTemplateId("portal::dw::section_draft_7_testuser"));
    assertEquals(0L, windowKindService.getSectionTemplateId("group::/spaces/team::section_draft_7_testuser"));
    assertEquals(0L, windowKindService.getSectionTemplateId("portal::global::home_draft_testuser"));
    assertEquals(0L, windowKindService.getSectionTemplateId("portal::global::section_draft_99999999999999999999_testuser"));
    assertEquals(0L, windowKindService.getSectionTemplateId("not a reference"));
    assertEquals(0L, windowKindService.getSectionTemplateId(null));
  }

  /**
   * Fails the mutants matching another template's names, or an unanchored
   * marker, which would delete another template's applications
   */
  @Test
  public void getSectionTemplateDraftStorageIdReadsTheNamesOfThatTemplateOnly() {
    assertEquals("12", windowKindService.getSectionTemplateDraftStorageId(SECTION_DRAFT_NAME, 7L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId(SECTION_DRAFT_NAME, 77L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId("Untitled-12-sdraft-77-1b4e28ba", 7L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId("Untitled-12-x-sdraft-7-1b4e28ba", 7L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId("Untitled-12-sdraft-99999999999999999999-1b4e28ba", 7L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId(PAGE_NAME, 7L));
    assertNull(windowKindService.getSectionTemplateDraftStorageId(null, 7L));
    assertEquals("Untitled-%-sdraft-7-%", windowKindService.getSectionTemplateDraftNamePattern(7L));
  }

  @Test
  public void isSectionTemplateDraftNameTellsTheMarkedNamesOnly() {
    assertTrue(windowKindService.isSectionTemplateDraftName(SECTION_DRAFT_NAME));
    assertFalse(windowKindService.isSectionTemplateDraftName(PAGE_NAME));
    assertFalse(windowKindService.isSectionTemplateDraftName(SITE_NAME));
    assertFalse(windowKindService.isSectionTemplateDraftName("Untitled-12-x-sdraft-7-1b4e28ba"));
    assertFalse(windowKindService.isSectionTemplateDraftName(null));
  }

  /**
   * A space's page reached through a portal site's navigation is still a page
   * of the space: fails the mutant keying a page window on anything but its
   * page's site, where its apps would take the platform audience and outlive
   * the space
   */
  @Test
  public void getContextSpaceIdRecordsTheSpaceOwningTheRecordedPagesSite() {
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(7L));

    assertEquals(7L, windowKindService.getContextSpaceId(PAGE_NAME, PAGE_REFERENCE));
    assertEquals(7L, windowKindService.getContextSpaceId(SITE_NAME, PAGE_REFERENCE));
    assertEquals(0L, windowKindService.getContextSpaceId(PAGE_NAME, "portal::meeds::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(SITE_NAME, "portal::meeds::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(SITE_NAME, "group::/spaces/deleted::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(SHARED_NAME, PAGE_REFERENCE));
  }

  /**
   * A space's public site is a portal site carrying the space's id: fails the
   * mutant reading group sites only, where a window of the public site, on a
   * page or in its layout, would take the platform context
   */
  @Test
  public void getContextSpaceIdRecordsTheSpaceOfAPublicSite() {
    PortalConfig publicSite = mock(PortalConfig.class);
    when(publicSite.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID)).thenReturn("9");
    when(layoutService.getPortalConfig(SiteKey.portal("space1public"))).thenReturn(publicSite);
    when(spaceService.getSpaceById("9")).thenReturn(space(9L));
    PortalConfig deletedSpaceSite = mock(PortalConfig.class);
    when(deletedSpaceSite.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID)).thenReturn("10");
    when(layoutService.getPortalConfig(SiteKey.portal("deletedpublic"))).thenReturn(deletedSpaceSite);

    assertEquals(9L, windowKindService.getContextSpaceId(PAGE_NAME, "portal::space1public::home"));
    assertEquals(9L, windowKindService.getContextSpaceId(SITE_NAME, "portal::space1public::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(PAGE_NAME, "portal::deletedpublic::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(PAGE_NAME, "portal::meeds::home"));
  }

  /**
   * Fails the mutant missing a deleted space's site, group or public, where a
   * window of a deleted space would create an application for every platform
   * user; the mutant missing a removed portal site, as a space's public site
   * is once its space's deletion completes; and the mutant taking any other
   * site, or a shared-layout window, for a deleted context
   */
  @Test
  public void isContextDeletedForTheSiteOfASpaceThatNoLongerExists() {
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(7L));
    PortalConfig publicSite = mock(PortalConfig.class);
    when(publicSite.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID)).thenReturn("10");
    when(layoutService.getPortalConfig(SiteKey.portal("deletedpublic"))).thenReturn(publicSite);
    when(layoutService.getPortalConfig(SiteKey.portal("meeds"))).thenReturn(portalConfig);

    assertTrue(windowKindService.isContextDeleted(PAGE_NAME, "group::/spaces/deleted::home"));
    assertTrue(windowKindService.isContextDeleted(SITE_NAME, "portal::deletedpublic::home"));
    assertTrue(windowKindService.isContextDeleted(SITE_NAME, "portal::removedpublic::home"));
    assertFalse(windowKindService.isContextDeleted(PAGE_NAME, PAGE_REFERENCE));
    assertFalse(windowKindService.isContextDeleted(PAGE_NAME, "group::/platform/users::home"));
    assertFalse(windowKindService.isContextDeleted(PAGE_NAME, "portal::meeds::home"));
    assertFalse(windowKindService.isContextDeleted(PAGE_NAME, "group_template::workspace::home"));
    assertFalse(windowKindService.isContextDeleted(SHARED_NAME, "group::/spaces/deleted::home"));
  }

  /**
   * The shared-layout reference is never read as a site: fails the mutants
   * telling a shared-layout window by its name only, where the applications of
   * a window of a configured shared layout would take the audience of a space
   * the global site resolved to, or be refused where it resolved to none
   */
  @Test
  public void aConfiguredSharedLayoutWindowHasThePlatformContext() {
    String configuredName = "shared-shortcuts";
    PortalConfig site = mock(PortalConfig.class);
    lenient().when(site.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID)).thenReturn("7");
    lenient().when(layoutService.getPortalConfig(SiteKey.portal("global"))).thenReturn(site);
    lenient().when(spaceService.getSpaceById("7")).thenReturn(space(7L));

    assertEquals(0L, windowKindService.getContextSpaceId(configuredName, SHARED_LAYOUT_REFERENCE));
    when(layoutService.getPortalConfig(SiteKey.portal("global"))).thenReturn(null);
    assertFalse(windowKindService.isContextDeleted(configuredName, SHARED_LAYOUT_REFERENCE));
  }

  @Test
  public void getContextSpaceIdRecordsThePlatformContextForATemplateWindow() {
    lenient().when(spaceService.getSpaceByGroupId(anyString())).thenReturn(space(7L));
    PortalConfig site = mock(PortalConfig.class);
    lenient().when(site.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID)).thenReturn("7");
    lenient().when(layoutService.getPortalConfig(any(SiteKey.class))).thenReturn(site);
    lenient().when(spaceService.getSpaceById("7")).thenReturn(space(7L));

    assertEquals(0L, windowKindService.getContextSpaceId(PAGE_NAME, "group_template::workspace::home"));
    assertEquals(0L, windowKindService.getContextSpaceId(PAGE_NAME, "portal_template::intranet::home"));
    assertEquals(7L, windowKindService.getContextSpaceId(PAGE_NAME, "group::/spaces/space1::home"));
  }

  @Test
  public void getSettingPageReferencePutsASiteLayoutWindowOnTheSiteWhoseLayoutHoldsIt() {
    assertEquals("portal::meeds::profile",
                 windowKindService.getSettingPageReference(SITE_NAME, "portal::global::profile", SiteKey.portal("meeds")));
    assertEquals("portal::meeds::stream",
                 windowKindService.getSettingPageReference(SITE_NAME, "portal::mycraft::stream", SiteKey.portal("meeds")));
    assertEquals("group::/spaces/space1::profile",
                 windowKindService.getSettingPageReference(SITE_NAME,
                                                         "portal::global::profile",
                                                         SiteKey.group("/spaces/space1")));
  }

  @Test
  public void getSettingPageReferenceKeepsTheRenderedPageOfAnyOtherWindow() {
    assertEquals("portal::global::profile",
                 windowKindService.getSettingPageReference(PAGE_NAME, "portal::global::profile", SiteKey.portal("meeds")));
    assertEquals("portal::global::profile",
                 windowKindService.getSettingPageReference(SHARED_NAME, "portal::global::profile", SiteKey.portal("meeds")));
    assertEquals("portal::global::profile",
                 windowKindService.getSettingPageReference(SITE_NAME, "portal::global::profile", null));
    assertEquals("not a page", windowKindService.getSettingPageReference(SITE_NAME, "not a page", SiteKey.portal("meeds")));
  }

  /**
   * A site-layout window of the meta portal's layout is rendered with the
   * pages of other sites and under every displayed site, and gets a new
   * storage id on each publish of that layout: fails the mutant recording the
   * rendered page, where the window takes the right of the rendered page's site
   */
  @Test
  public void siteLayoutWindowKeepsItsRightWhateverPageRendersIt() {
    String name = "Untitled-13-site-0a1b2c3d-0000-0000-0000-000000000012";
    String recordedPage = windowKindService.getSettingPageReference(name, "portal::meeds::home", SiteKey.portal("meeds"));
    long recordedSpaceId = windowKindService.getContextSpaceId(name, recordedPage);
    when(cmsService.getSetting(SETTING_TYPE, name)).thenReturn(setting(name, recordedPage, recordedSpaceId));

    allowSiteEdit(SiteKey.portal("meeds"), mockUser(false));
    assertTrue(windowKindService.canEditSettings(SETTING_TYPE, name, USERNAME));
  }

  /**
   * Fails the mutant recording the rendered page: a space site's layout
   * window first rendered with a page of another site would take the platform
   * context, its apps the platform audience, and would not be deleted with
   * the space
   */
  @Test
  public void siteLayoutWindowOfASpaceSiteRecordsTheSpaceWhateverPageRendersIt() {
    Space space = new Space();
    space.setId(7L);
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space);

    String recordedPage = windowKindService.getSettingPageReference(SITE_NAME,
                                                                  "portal::global::profile",
                                                                  SiteKey.group("/spaces/space1"));

    assertEquals(7L, windowKindService.getContextSpaceId(SITE_NAME, recordedPage));
  }

  /**
   * The rule a page window's setting gets once created, computed before it
   * exists: the plugin of the layout tools asks it from the live page it
   * configures, never from a window preference
   */
  @Test
  public void canEditPageWindowSettingsIsThePageWindowRuleBeforeItsSettingExists() {
    Identity identity = mockUser(false);
    when(spaceService.getSpaceByGroupId("/spaces/space1")).thenReturn(space(5L));

    assertFalse(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, USERNAME));
    when(cmsService.hasEditPermission(identity, PAGE_REFERENCE, 5)).thenReturn(true);
    assertTrue(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, USERNAME));
    Identity guest = mock(Identity.class);
    lenient().when(userAcl.getUserIdentity(IdentityConstants.ANONIM)).thenReturn(guest);
    lenient().when(cmsService.hasEditPermission(guest, PAGE_REFERENCE, 5)).thenReturn(true);
    assertFalse(windowKindService.canEditPageWindowSettings(null, USERNAME));
    assertFalse(windowKindService.canEditPageWindowSettings(" ", USERNAME));
    assertFalse(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, null));
    assertFalse(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, IdentityConstants.ANONIM));
    verify(cmsService, never()).getSetting(anyString(), anyString());
  }

  @Test
  public void canEditPageWindowSettingsRefusesAnUnknownUser() {
    lenient().when(cmsService.hasEditPermission(any(), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, USERNAME));
  }

  @Test
  public void canEditPageWindowSettingsOfASectionTemplateDraftPageIsAdministratorOnly() {
    Identity identity = mockUser(false);
    lenient().when(cmsService.hasEditPermission(any(Identity.class), anyString(), anyLong())).thenReturn(true);

    assertFalse(windowKindService.canEditPageWindowSettings(SECTION_DRAFT_PAGE, USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(windowKindService.canEditPageWindowSettings(SECTION_DRAFT_PAGE, USERNAME));
  }

  @Test
  public void canEditSiteLayoutWindowSettingsIsTheSiteEditRight() {
    Identity identity = mockUser(false);
    SiteKey siteKey = SiteKey.portal("classic");

    assertFalse(windowKindService.canEditSiteLayoutWindowSettings(siteKey, USERNAME));
    PortalConfig site = allowSiteEdit(siteKey, identity);
    assertTrue(windowKindService.canEditSiteLayoutWindowSettings(siteKey, USERNAME));
    Identity guest = mock(Identity.class);
    lenient().when(userAcl.getUserIdentity(IdentityConstants.ANONIM)).thenReturn(guest);
    lenient().when(userAcl.hasEditPermission(site, guest)).thenReturn(true);
    assertFalse(windowKindService.canEditSiteLayoutWindowSettings(null, USERNAME));
    assertFalse(windowKindService.canEditSiteLayoutWindowSettings(siteKey, null));
    assertFalse(windowKindService.canEditSiteLayoutWindowSettings(siteKey, IdentityConstants.ANONIM));
  }

  @Test
  public void canEditSiteLayoutWindowSettingsRefusesAnUnknownUser() {
    SiteKey siteKey = SiteKey.portal("classic");
    lenient().when(layoutService.getPortalConfig(siteKey)).thenReturn(portalConfig);

    assertFalse(windowKindService.canEditSiteLayoutWindowSettings(siteKey, USERNAME));
  }

  @Test
  public void siteLayoutWindowIsToldByItsNameUnlessRecordedOnASectionDraft() {
    assertTrue(windowKindService.isSiteLayoutWindow(SITE_NAME, PAGE_REFERENCE));
    assertFalse(windowKindService.isSiteLayoutWindow(SITE_NAME, SECTION_DRAFT_PAGE));
    assertFalse(windowKindService.isSiteLayoutWindow(PAGE_NAME, PAGE_REFERENCE));
    assertFalse(windowKindService.isSiteLayoutWindow(SHARED_NAME, PAGE_REFERENCE));
  }

  @Test
  public void siteLayoutWindowIsViewedWithTheAccessOfItsSite() {
    PortalConfig site = new PortalConfig("group", "/spaces/space1");
    when(layoutService.getPortalConfig(SiteKey.group("/spaces/space1"))).thenReturn(site);
    Identity member = new Identity(USERNAME);
    when(userAcl.hasAccessPermission(site, member)).thenReturn(true);
    // A site open to Everyone: the ACL lets a guest through, the guard refuses it
    Identity guest = new Identity(IdentityConstants.ANONIM);
    lenient().when(userAcl.hasAccessPermission(site, guest)).thenReturn(true);

    assertTrue(windowKindService.canViewSiteLayoutWindow(PAGE_REFERENCE, member));
    assertFalse(windowKindService.canViewSiteLayoutWindow(PAGE_REFERENCE, new Identity("other")));
    assertFalse(windowKindService.canViewSiteLayoutWindow(PAGE_REFERENCE, guest));
    assertFalse(windowKindService.canViewSiteLayoutWindow(PAGE_REFERENCE, null));
    assertFalse(windowKindService.canViewSiteLayoutWindow("portal::gone::home", member), "A deleted site refuses everyone");
  }

  @Test
  public void metaPortalLayoutWindowIsViewedWithTheAccessOfAnyDisplayedSite() {
    when(portalConfigService.getMetaPortal()).thenReturn("meta");
    when(layoutService.getPortalConfig(SiteKey.portal("meta"))).thenReturn(new PortalConfig("portal", "meta"));
    PortalConfig displayedSite = new PortalConfig("portal", "public");
    when(layoutService.getSites(any(SiteFilter.class))).thenReturn(List.of(displayedSite));
    Identity member = new Identity(USERNAME);
    when(userAcl.hasAccessPermission(displayedSite, member)).thenReturn(true);

    // The meta portal's layout shows on the displayed sites too
    assertTrue(windowKindService.canViewSiteLayoutWindow("portal::meta::home", member));
    assertFalse(windowKindService.canViewSiteLayoutWindow("portal::meta::home", new Identity("other")));
  }

  @Test
  public void getWindowKindTellsTheKindFromTheMarkerOfTheName() {
    assertEquals(WindowKind.PAGE, windowKindService.getWindowKind(PAGE_NAME));
    assertEquals(WindowKind.SITE_LAYOUT, windowKindService.getWindowKind(SITE_NAME));
    assertEquals(WindowKind.SHARED_LAYOUT, windowKindService.getWindowKind(SHARED_NAME));
    assertEquals(WindowKind.SECTION_TEMPLATE_DRAFT, windowKindService.getWindowKind(SECTION_DRAFT_NAME));
    assertEquals(WindowKind.PAGE, windowKindService.getWindowKind("Untitled-12-x-site-1b4e28ba"));
    assertEquals(WindowKind.PAGE, windowKindService.getWindowKind(null));
  }

  /**
   * A draft's duplicate of a window gets a new name: fails the mutant
   * generating an unmarked name, which would hand a site-layout or
   * shared-layout window the right of a page window
   */
  @Test
  public void generateSettingNameLikeKeepsTheKindAndTheStorageIdOfTheOldName() {
    String site = windowKindService.generateSettingNameLike(SITE_NAME);
    String shared = windowKindService.generateSettingNameLike(SHARED_NAME);
    String page = windowKindService.generateSettingNameLike(PAGE_NAME);
    String draft = windowKindService.generateSettingNameLike(SECTION_DRAFT_NAME);

    assertTrue(site.matches("^Untitled-12-site-[0-9a-f]{8}-[0-9a-f-]{27}$"), site);
    assertTrue(shared.matches("^Untitled-12-shared-[0-9a-f]{8}-[0-9a-f-]{27}$"), shared);
    assertTrue(page.matches("^Untitled-12-[0-9a-f]{8}-[0-9a-f-]{27}$"), page);
    assertTrue(draft.matches("^Untitled-12-sdraft-7-[0-9a-f]{8}-[0-9a-f-]{27}$"), draft);
    assertNotEquals(SITE_NAME, site);
    assertTrue(windowKindService.generateSettingNameLike("window").matches("^Untitled--[0-9a-f]{8}-[0-9a-f-]{27}$"));
  }

  @Test
  public void kindChecksAcceptANullName() {
    assertFalse(windowKindService.isSiteLayoutWindow(null, PAGE_REFERENCE));
    assertFalse(windowKindService.isSharedLayoutWindow(null, PAGE_REFERENCE));
    assertTrue(windowKindService.isSharedLayoutWindow(null, SHARED_LAYOUT_REFERENCE));
    assertEquals(PAGE_REFERENCE, windowKindService.getSettingPageReference(null, PAGE_REFERENCE, SiteKey.portal("dw")));
  }

  private PortalConfig allowSiteEdit(SiteKey siteKey, Identity identity) {
    PortalConfig site = mock(PortalConfig.class);
    when(layoutService.getPortalConfig(siteKey)).thenReturn(site);
    when(userAcl.hasEditPermission(site, identity)).thenReturn(true);
    return site;
  }

  private Identity mockUser(boolean administrator) {
    Identity identity = mock(Identity.class);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(userAcl.isAdministrator(identity)).thenReturn(administrator);
    return identity;
  }

  private static Space space(long id) {
    Space space = new Space();
    space.setId(id);
    return space;
  }

  private CMSSetting setting(String name, String pageReference, long spaceId) {
    return new CMSSetting(SETTING_TYPE, name, pageReference, spaceId);
  }

}
