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
import java.util.ResourceBundle;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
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
 * windows have a CMS setting of the application's type
 */
public abstract class CMSHiddenApplicationPlugin implements HiddenApplicationPlugin {

  private static final int         MAX_SITES = 1000;

  @Autowired
  private CMSService               cmsService;

  @Autowired
  private LayoutService            layoutService;

  @Autowired
  private UserPortalConfigService  portalConfigService;

  @Autowired
  private UserACL                  userAcl;

  @Autowired
  @Lazy
  private HiddenApplicationService hiddenApplicationService;

  @Autowired
  private ResourceBundleService    resourceBundleService;

  protected abstract String getBundleName();

  protected abstract String getTitleKey();

  @Override
  public HiddenApplication getApplication(String name, String language) {
    CMSSetting setting = cmsService.getSetting(getApplicationType(), name);
    if (setting == null) {
      return null;
    }
    return new HiddenApplication(getApplicationType(),
                                 name,
                                 getTitle(language),
                                 isSharedLayoutWindow(setting) || getLayoutSite(setting) != null ? null : setting.getPageReference(),
                                 hiddenApplicationService.isHideAllowed(getApplicationType(), name));
  }

  @Override
  public boolean canView(String name, Identity identity) {
    CMSSetting setting = cmsService.getSetting(getApplicationType(), name);
    if (setting != null && isSharedLayoutWindow(setting)) {
      // The shared layout shows to every user, its reference names no page to read access permissions from
      return identity != null && !IdentityConstants.ANONIM.equals(identity.getUserId());
    }
    PortalConfig layoutSite = setting == null ? null : getLayoutSite(setting);
    if (layoutSite == null) {
      return cmsService.hasAccessPermission(identity, getApplicationType(), name);
    }
    // The meta portal's layout shows on the displayed sites too
    return userAcl.hasAccessPermission(layoutSite, identity)
           || (isMetaPortal(layoutSite)
               && getDisplayedSites().stream().anyMatch(site -> userAcl.hasAccessPermission(site, identity)));
  }

  private boolean isSharedLayoutWindow(CMSSetting setting) {
    return StringUtils.equals(setting.getPageReference(), WindowKindService.SHARED_LAYOUT_REFERENCE);
  }

  private List<PortalConfig> getDisplayedSites() {
    SiteFilter filter = new SiteFilter();
    filter.setSiteType(SiteType.PORTAL);
    filter.setFilterByDisplayed(true);
    filter.setDisplayed(true);
    return layoutService.getSites(filter);
  }

  /**
   * @return the site whose layout holds the window, which then shows on every
   *         page of the site and not only on the one its setting records, null
   *         for a window of a page
   */
  private PortalConfig getLayoutSite(CMSSetting setting) {
    Page page = layoutService.getPage(PageKey.parse(setting.getPageReference()));
    if (page != null && PageContentBlockUtils.hasWidgetWithSettingName(layoutService, page, setting.getName())) {
      return null;
    }
    PortalConfig site = findLayoutSite(Stream.of(getSiteKey(setting), SiteKey.portal(portalConfigService.getMetaPortal())),
                                       setting.getName());
    if (site == null) {
      // A window first rendered in a site's draft records the page of the meta portal's first node, which any site can own
      site = findLayoutSite(layoutService.getSiteNames(SiteType.PORTAL, 0, MAX_SITES).stream().map(SiteKey::portal),
                            setting.getName());
    }
    return site;
  }

  private PortalConfig findLayoutSite(Stream<SiteKey> siteKeys, String name) {
    return siteKeys.map(layoutService::getPortalConfig)
                   .filter(site -> site != null
                                   && site.getPortalLayout() != null
                                   && PageContentBlockUtils.hasWidgetWithSettingName(layoutService, site.getPortalLayout(), name))
                   .findFirst()
                   .orElse(null);
  }

  private SiteKey getSiteKey(CMSSetting setting) {
    return PageKey.parse(setting.getPageReference()).getSite();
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
