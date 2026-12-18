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

import java.util.Collection;
import java.util.function.Supplier;

import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.security.Identity;

import io.meeds.social.cms.model.WindowKind;

/**
 * One right per kind of window, for any CMS portlet: a window of a page is
 * edited with the page-content right, a window of a site layout by whoever may
 * edit that site, a window of the layout shared by every site by
 * administrators. The kind is told by a marker of the setting name generated
 * for the window, or by the page reference its setting records.
 */
public interface WindowKindService {

  /**
   * Reference a shared-layout window's setting records in place of a page: a
   * window of a configured shared layout has no storage id, so no generated
   * name to carry its kind. It names no page.
   */
  String SHARED_LAYOUT_REFERENCE = "portal::global::sharedlayout";

  /**
   * Whether a user may change the settings of a window: the page-content right
   * of the window's page, in the space owning that page's site, whatever space
   * its setting recorded, the site edit right for a site-layout window,
   * administrators only for a shared-layout window, whose context is the
   * platform's, and for a window whose setting was recorded on a
   * section-template draft page, whatever its name.
   *
   * @param settingType the CMS setting type of the portlet
   * @param settingName the window's CMS setting name
   * @param username the user, null or anonymous for a guest
   * @return true when the user may write the window's settings, false when
   *         the window has no setting
   */
  boolean canEditSettings(String settingType, String settingName, String username);

  /**
   * Whether a user may change the settings of a page window whose setting
   * records the page, or would record it once created: administrators only on
   * a section-template draft page, else the page-content right in the space
   * owning the page's site.
   *
   * @param pageReference the live page holding the window
   * @param username the user, null or anonymous for a guest
   * @return true when the user may write the window's settings
   */
  boolean canEditPageWindowSettings(String pageReference, String username);

  /**
   * Whether a user may change the settings of a site-layout window of a site,
   * before or after its setting exists: the site edit right.
   *
   * @param siteKey the site whose layout holds the window, a draft site
   *          included
   * @param username the user, null or anonymous for a guest
   * @return true when the user may write the window's settings
   */
  boolean canEditSiteLayoutWindowSettings(SiteKey siteKey, String username);

  /**
   * Whether a user may view a site-layout window, which shows on every page of
   * its site: the site's access permissions, not those of the page its
   * setting records
   *
   * @param pageReference the page reference the window's setting records
   * @param identity the user's identity, null for a guest
   * @return true when the user may access the layout's site
   */
  boolean canViewSiteLayoutWindow(String pageReference, Identity identity);

  /**
   * @param settingName a window's CMS setting name
   * @return the kind of window a setting name was generated for, from its
   *         marker
   */
  WindowKind getWindowKind(String settingName);

  /**
   * @param settingName a window's CMS setting name
   * @param pageReference the page reference its setting records
   * @return whether a setting is a shared-layout window's: its generated name,
   *         or the reference a window of a configured shared layout records
   */
  boolean isSharedLayoutWindow(String settingName, String pageReference);

  /**
   * @param settingName a window's CMS setting name
   * @param pageReference the page reference its setting records
   * @return whether a setting is a site-layout window's: its generated name,
   *         unless the setting was recorded on a section-template draft page.
   *         Its setting records a page of the layout's site, the one first
   *         rendered, which doesn't hold the window
   */
  boolean isSiteLayoutWindow(String settingName, String pageReference);

  /**
   * Generates the setting name of a window: Untitled-STORAGEID-UUID for a page
   * window, with a site- or shared- marker before the UUID for a site-layout or
   * a shared-layout window, so that its name tells which right and which
   * context apply to it.
   *
   * @param storageId the window's storage id
   * @param windowKind where the window is placed
   * @return a new setting name
   */
  String generateSettingName(String storageId, WindowKind windowKind);

  /**
   * Generates the setting name of a window of a section-template draft page:
   * Untitled-STORAGEID-sdraft-TEMPLATEID-UUID, so that the applications of the
   * template's earlier editing sessions, and those to delete with the
   * template, are told by their owner's name.
   *
   * @param storageId the window's storage id
   * @param templateId the section template id
   * @return a new setting name
   */
  String generateSectionTemplateDraftSettingName(String storageId, long templateId);

  /**
   * Generates the name of a window that replaces another one in the same
   * place, a draft's duplicate of its live window: its storage id and its kind
   * marker are the old name's.
   *
   * @param settingName the name of the window to replace
   * @return a new setting name of the same kind of window
   */
  String generateSettingNameLike(String settingName);

  /**
   * @param pageReference a page reference
   * @return the id of the section template whose draft page the reference
   *         names, section_draft_TEMPLATE_USER in the global site, 0 for any
   *         other page
   */
  long getSectionTemplateId(String pageReference);

  /**
   * @param settingName a window's CMS setting name
   * @return true when the name was generated for a window of a
   *         section-template draft page
   */
  boolean isSectionTemplateDraftName(String settingName);

  /**
   * @param settingName a window's CMS setting name
   * @param templateId a section template id
   * @return the storage id of the window of that template's draft page the
   *         name was generated for, null for any other name
   */
  String getSectionTemplateDraftStorageId(String settingName, long templateId);

  /**
   * @param templateId a section template id
   * @return a LIKE pattern matching at least the setting names generated for
   *         the windows of that template's draft pages, to check one by one
   *         with {@link #getSectionTemplateDraftStorageId(String, long)}
   */
  String getSectionTemplateDraftNamePattern(long templateId);

  /**
   * Decides the space a window's setting records: the space owning the site of
   * the recorded page reference, for a page window as for a site-layout
   * window, whose recorded page is on the site whose layout holds it, whatever
   * site's navigation rendered the page; none for a shared-layout window,
   * which a configured layout renders on every page of the sites it serves.
   *
   * @param settingName the window's CMS setting name
   * @param pageReference the page reference the window's setting records, see
   *          {@link #getSettingPageReference(String, String, SiteKey)}
   * @return the space id to record, 0 for the platform context
   */
  long getContextSpaceId(String settingName, String pageReference);

  /**
   * Whether a window's context no longer exists: the page its setting records
   * is on a space's group site, or on a space's public site, and that space is
   * gone, or on a portal site that was removed. A shared-layout window's
   * context is the platform's.
   *
   * @param settingName the window's CMS setting name
   * @param pageReference the page reference the window's setting records
   * @return true when the window's space or portal site was deleted
   */
  boolean isContextDeleted(String settingName, String pageReference);

  /**
   * Decides the page reference a window's setting records and is compared
   * with: for a site-layout window, the rendered page's name on the site whose
   * layout holds the window, whatever page and site render it, so that its
   * context, its right and the check of its name follow that site; the
   * rendered page otherwise. A site renders the pages of other sites, and a
   * displayed site renders the meta portal's layout.
   *
   * @param settingName the window's CMS setting name
   * @param pageReference the page the window is rendered on
   * @param layoutSite the site whose layout holds a site-layout window
   * @return the page reference to record and compare
   */
  String getSettingPageReference(String settingName, String pageReference, SiteKey layoutSite);

  /**
   * Whether a window keeps the setting name its preferences carry. A layout
   * copy carries the preferences of its source, the setting name included, and
   * a page editor may rewrite it: such a window would act in the context of
   * another window's setting. It keeps its name when the name was generated
   * for it: its storage id and the marker of its kind of window. Otherwise, a
   * page window keeps an unmarked name recorded on this page that no other
   * window of the page carries, and a site-layout window keeps a site-marked
   * name recorded on this site that no other window of the site carries. Every
   * other name is given up, a shared-layout window's and a section-template
   * draft window's included. The decision on a name generated for another
   * storage id is memoised per window.
   *
   * @param settingType the CMS setting type of the portlet
   * @param settingName the name the window's preferences carry, not blank
   * @param storageId the window's storage id, not blank
   * @param windowKind where the window is placed
   * @param pageReference the page reference the window's setting records, see
   *          {@link #getSettingPageReference(String, String, SiteKey)}
   * @param otherWindowNames reads the setting names of the other windows of
   *          the page, or of the site for a site-layout window
   * @return true when the window keeps its setting name
   */
  boolean keepsSettingName(String settingType,
                           String settingName,
                           String storageId,
                           WindowKind windowKind,
                           String pageReference,
                           Supplier<Collection<String>> otherWindowNames);

}
