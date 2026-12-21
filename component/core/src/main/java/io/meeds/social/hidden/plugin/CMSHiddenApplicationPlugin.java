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
package io.meeds.social.hidden.plugin;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.cms.utils.PageContentBlockUtils;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * Lets each user hide a window whose editor allowed it, for a portlet whose
 * windows have a CMS setting of the application's type. Whether a window
 * allows it is read from its own settings preference, the one its render
 * reads, in the layout its setting records.
 */
public abstract class CMSHiddenApplicationPlugin implements HiddenApplicationPlugin {

  @Autowired
  private CMSService              cmsService;

  @Autowired
  private WindowKindService       windowKindService;

  @Autowired
  private LayoutService           layoutService;

  @Autowired
  private UserPortalConfigService portalConfigService;

  @Autowired
  private UserACL                 userAcl;

  @Autowired
  private ResourceBundleService   resourceBundleService;

  // Kept by name, as the window reads it: the service resolves its plugins at each call
  @Autowired
  private HiddenApplicationService hiddenApplicationService;

  protected abstract String getBundleName();

  protected abstract String getTitleKey();

  @Override
  public HiddenApplication getApplication(String name, String language) {
    CMSSetting setting = cmsService.getSetting(getApplicationType(), name);
    if (setting == null) {
      return null;
    }
    Portlet preferences = getWindowPreferences(setting);
    if (preferences == null) {
      // Its setting outlives a window removed from the layout it records
      return null;
    }
    HiddenApplication application = new HiddenApplication(getApplicationType(),
                                                          name,
                                                          getTitle(language),
                                                          isLayoutWindow(setting) ? null : setting.getPageReference(),
                                                          hiddenApplicationService.isHideAllowed(getApplicationType(), name));
    // A page window records the page it is put on
    application.setOwnPage(true);
    return application;
  }

  @Override
  public boolean canView(String name, Identity identity) {
    CMSSetting setting = cmsService.getSetting(getApplicationType(), name);
    if (setting != null && isSharedLayoutWindow(setting)) {
      // The shared layout shows to every user, its reference names no page to read access permissions from
      return identity != null && !IdentityConstants.ANONIM.equals(identity.getUserId());
    }
    PortalConfig layoutSite = setting == null || !isSiteLayoutWindow(setting) ? null : getLayoutSite(setting);
    if (layoutSite == null) {
      return cmsService.hasAccessPermission(identity, getApplicationType(), name);
    }
    // The meta portal's layout shows on the displayed sites too
    return userAcl.hasAccessPermission(layoutSite, identity)
           || (isMetaPortal(layoutSite)
               && getDisplayedSites().stream().anyMatch(site -> userAcl.hasAccessPermission(site, identity)));
  }

  private boolean isLayoutWindow(CMSSetting setting) {
    return isSharedLayoutWindow(setting) || isSiteLayoutWindow(setting);
  }

  private boolean isSharedLayoutWindow(CMSSetting setting) {
    return windowKindService.isSharedLayoutWindow(setting.getName(), setting.getPageReference());
  }

  private boolean isSiteLayoutWindow(CMSSetting setting) {
    return windowKindService.isSiteLayoutWindow(setting.getName(), setting.getPageReference());
  }

  /**
   * @return the preferences of the window in the layout its setting records,
   *         null when no window there carries its name anymore
   */
  private Portlet getWindowPreferences(CMSSetting setting) {
    if (isSharedLayoutWindow(setting)) {
      // A site's own shared layout, else the default one, which the meta portal's answer falls back to
      return getSharedLayoutSiteNames().stream()
                                       .map(layoutService::getSharedLayout)
                                       .map(layout -> findWindow(layout, setting))
                                       .filter(Objects::nonNull)
                                       .findFirst()
                                       .orElse(null);
    } else if (isSiteLayoutWindow(setting)) {
      PortalConfig site = getLayoutSite(setting);
      return site == null ? null : findWindow(site.getPortalLayout(), setting);
    } else {
      return findWindow(layoutService.getPage(PageKey.parse(setting.getPageReference())), setting);
    }
  }

  private Portlet findWindow(ModelObject layout, CMSSetting setting) {
    return layout == null ? null : PageContentBlockUtils.findWidgetPreferences(layoutService, layout, setting.getName(), true);
  }

  /** The site whose layout holds a site-layout window: its setting records a page of that site */
  private PortalConfig getLayoutSite(CMSSetting setting) {
    return layoutService.getPortalConfig(PageKey.parse(setting.getPageReference()).getSite());
  }

  private List<String> getSharedLayoutSiteNames() {
    return Stream.concat(Stream.of(portalConfigService.getMetaPortal()),
                         getDisplayedSites().stream().map(PortalConfig::getName))
                 .distinct()
                 .toList();
  }

  private List<PortalConfig> getDisplayedSites() {
    SiteFilter filter = new SiteFilter();
    filter.setSiteType(SiteType.PORTAL);
    filter.setFilterByDisplayed(true);
    filter.setDisplayed(true);
    return layoutService.getSites(filter);
  }

  private boolean isMetaPortal(PortalConfig site) {
    return StringUtils.equals(site.getType(), SiteType.PORTAL.getName())
           && StringUtils.equals(site.getName(), portalConfigService.getMetaPortal());
  }

  private String getTitle(String language) {
    Locale locale = StringUtils.isBlank(language) ? Locale.ENGLISH : Locale.forLanguageTag(language.replace('_', '-'));
    ResourceBundle bundle = resourceBundleService.getResourceBundle(getBundleName(), locale);
    return bundle != null && bundle.containsKey(getTitleKey()) ? bundle.getString(getTitleKey()) : null;
  }

}
