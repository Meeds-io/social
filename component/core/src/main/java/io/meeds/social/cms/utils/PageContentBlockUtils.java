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

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

/**
 * Shared helpers telling whether a {@link io.meeds.social.cms.model.CMSSetting}
 * is still backed by a widget actually present on its page's layout.
 * <p>
 * This rule has to be applied identically by everything that decides what
 * belongs in the "page" search index: a {@code CMSSetting} surviving after
 * its widget was removed from the page doesn't count as a live content
 * block — nothing ever deletes that setting, and the plugin's own content
 * (e.g. the note it names) can very well still resolve just fine, so
 * content availability alone can't tell the two cases apart. Applying the
 * rule in the incremental indexing listener but not in the connector's
 * {@code getAllIds} would make every full reindex resurrect exactly the
 * blocks the listener had removed.
 */
public class PageContentBlockUtils {

  /** Class-level logger. */
  private static final Log    LOG                            = ExoLogger.getExoLogger(PageContentBlockUtils.class);

  /**
   * The portlet preference holding a content-block widget's {@link io.meeds.social.cms.model.CMSSetting}
   * name — must match {@code io.meeds.social.portlet.CMSPortlet.NAME}
   * (component/web can't be depended on from here, so the literal is
   * duplicated rather than shared).
   */
  public static final String  WIDGET_SETTING_NAME_PREFERENCE = "name";

  private PageContentBlockUtils() {
    // Utility class
  }

  /**
   * @param  layoutService used to load each widget's portlet preferences
   * @param  root          the page (or any container within it) to walk
   * @return the {@link io.meeds.social.cms.model.CMSSetting} names of every
   *         widget currently present anywhere in the page's layout tree,
   *         read from each widget's own {@value #WIDGET_SETTING_NAME_PREFERENCE}
   *         preference.
   */
  public static Set<String> collectWidgetSettingNames(LayoutService layoutService, ModelObject root) {
    Set<String> names = new HashSet<>();
    collectWidgetSettingNames(layoutService, root, names);
    return names;
  }

  private static void collectWidgetSettingNames(LayoutService layoutService, ModelObject node, Set<String> names) {
    if (node instanceof Application application) {
      String name = readWidgetSettingName(layoutService, application);
      if (StringUtils.isNotBlank(name)) {
        names.add(name);
      }
    } else if (node instanceof Container container && container.getChildren() != null) {
      container.getChildren().forEach(child -> collectWidgetSettingNames(layoutService, child, names));
    }
  }

  /**
   * Same rule as {@link #collectWidgetSettingNames}, for when only one setting
   * name is in question: stops at the first widget carrying it instead of
   * loading the portlet preferences of every widget on the page.
   *
   * @param  layoutService used to load each widget's portlet preferences
   * @param  node          the page (or any container within it) to walk
   * @param  settingName   the {@link io.meeds.social.cms.model.CMSSetting} name to look for
   * @return whether a widget currently present on the page carries that setting name
   */
  public static boolean hasWidgetWithSettingName(LayoutService layoutService, ModelObject node, String settingName) {
    return hasWidgetWithSettingName(layoutService, node, settingName, false);
  }

  /**
   * @param  strict whether a widget whose preferences cannot be read fails the
   *                search with an {@link IllegalStateException}, instead of
   *                counting as not carrying the setting name
   */
  public static boolean hasWidgetWithSettingName(LayoutService layoutService,
                                                 ModelObject node,
                                                 String settingName,
                                                 boolean strict) {
    return findWidgetPreferences(layoutService, node, settingName, strict) != null;
  }

  /**
   * @param  layoutService used to load each widget's portlet preferences
   * @param  node          the layout (or any container within it) to walk
   * @param  settingName   the {@link io.meeds.social.cms.model.CMSSetting} name to look for
   * @return the preferences of the first widget carrying that setting name,
   *         null when none does
   */
  public static Portlet findWidgetPreferences(LayoutService layoutService, ModelObject node, String settingName) {
    return findWidgetPreferences(layoutService, node, settingName, false);
  }

  /**
   * Where a window listed in Hidden content is, for a plugin whose setting
   * records one page while the window may be in a site's layout
   *
   * @param  layoutService used to load the layouts and the widgets' preferences
   * @param  pageReference the page the window's setting records
   * @param  metaPortal    the meta portal, whose layout shows on the other sites
   * @param  settingName   the window's setting name
   * @return               null when the window is in the layout of the page's
   *                       site or of the meta portal, else the page reference:
   *                       the window's own page, which the listing checks
   * @throws IllegalStateException when a widget's preferences cannot be read,
   *                                 so that no choice is dropped on a failed read
   */
  public static String getListedPageReference(LayoutService layoutService,
                                              String pageReference,
                                              String metaPortal,
                                              String settingName) {
    PageKey pageKey;
    try {
      pageKey = StringUtils.isBlank(pageReference) ? null : PageKey.parse(pageReference);
    } catch (RuntimeException e) {
      return pageReference;
    }
    if (pageKey == null) {
      return pageReference;
    }
    Page page = layoutService.getPage(pageKey);
    if (page != null && hasWidgetWithSettingName(layoutService, page, settingName, true)) {
      return pageReference;
    }
    boolean inLayout = Stream.of(pageKey.getSite(), StringUtils.isBlank(metaPortal) ? null : SiteKey.portal(metaPortal))
                             .filter(Objects::nonNull)
                             .distinct()
                             .map(layoutService::getPortalConfig)
                             .filter(site -> site != null && site.getPortalLayout() != null)
                             .anyMatch(site -> hasWidgetWithSettingName(layoutService, site.getPortalLayout(), settingName, true));
    return inLayout ? null : pageReference;
  }

  /**
   * @param  pageReference a page of the site whose layout holds the window, the
   *                       one its setting records
   * @return               the window's preferences in that site's layout, null
   *                       when it is not there
   * @throws IllegalStateException when a widget's preferences cannot be read
   */
  public static Portlet findSiteLayoutWindowPreferences(LayoutService layoutService, String pageReference, String settingName) {
    PortalConfig site = layoutService.getPortalConfig(PageKey.parse(pageReference).getSite());
    return site == null || site.getPortalLayout() == null ? null :
                                                            findWidgetPreferences(layoutService,
                                                                                  site.getPortalLayout(),
                                                                                  settingName,
                                                                                  true);
  }

  /**
   * @param  metaPortal the meta portal, whose shared layout is the default one
   * @return            the window's preferences in the first shared layout
   *                    that holds it, the meta portal's or a displayed site's
   *                    own, null when none does
   * @throws IllegalStateException when a widget's preferences cannot be read
   */
  public static Portlet findSharedLayoutWindowPreferences(LayoutService layoutService, String metaPortal, String settingName) {
    SiteFilter filter = new SiteFilter();
    filter.setSiteType(SiteType.PORTAL);
    filter.setFilterByDisplayed(true);
    filter.setDisplayed(true);
    return Stream.concat(Stream.of(metaPortal), layoutService.getSites(filter).stream().map(PortalConfig::getName))
                 .filter(StringUtils::isNotBlank)
                 .distinct()
                 .map(layoutService::getSharedLayout)
                 .filter(Objects::nonNull)
                 .map(layout -> findWidgetPreferences(layoutService, layout, settingName, true))
                 .filter(Objects::nonNull)
                 .findFirst()
                 .orElse(null);
  }

  /**
   * @param  strict whether a widget whose preferences cannot be read fails the
   *                search with an {@link IllegalStateException}, instead of
   *                counting as not carrying the setting name
   */
  public static Portlet findWidgetPreferences(LayoutService layoutService,
                                              ModelObject node,
                                              String settingName,
                                              boolean strict) {
    if (node instanceof Application application) {
      Portlet preferences = readWidgetPreferences(layoutService, application, strict);
      return preferences != null && StringUtils.equals(preferences.getValue(WIDGET_SETTING_NAME_PREFERENCE), settingName) ? preferences : null;
    } else if (node instanceof Container container && container.getChildren() != null) {
      IllegalStateException unreadable = null;
      for (ModelObject child : container.getChildren()) {
        try {
          Portlet preferences = findWidgetPreferences(layoutService, child, settingName, strict);
          if (preferences != null) {
            return preferences;
          }
        } catch (IllegalStateException e) {
          // The unreadable widget may be the one searched: fail only once no other one holds the name
          unreadable = unreadable == null ? e : unreadable;
        }
      }
      if (unreadable != null) {
        throw unreadable;
      }
    }
    return null;
  }

  private static String readWidgetSettingName(LayoutService layoutService, Application application) {
    Portlet preferences = readWidgetPreferences(layoutService, application, false);
    return preferences == null ? null : preferences.getValue(WIDGET_SETTING_NAME_PREFERENCE);
  }

  private static Portlet readWidgetPreferences(LayoutService layoutService, Application application, boolean strict) {
    try {
      // A configured layout, a shared layout's for instance, holds its preferences in the window itself
      if (application.getState() instanceof TransientApplicationState state) {
        return state.getContentState() instanceof Portlet preferences ? preferences : null;
      }
      return layoutService.load(application.getState());
    } catch (Exception e) {
      if (strict) {
        throw new IllegalStateException("Cannot load preferences of application " + application.getStorageId(), e);
      }
      LOG.debug("Cannot load preferences of application {}", application.getStorageId(), e);
      return null;
    }
  }

}
