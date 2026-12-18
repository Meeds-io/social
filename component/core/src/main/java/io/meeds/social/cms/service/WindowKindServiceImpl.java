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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;

public class WindowKindServiceImpl implements WindowKindService {

  private static final Log               LOG                       = ExoLogger.getLogger(WindowKindServiceImpl.class);

  /**
   * Name generated for a shared-layout window that has a storage id, which a
   * configured shared layout never gives
   */
  private static final Pattern           SHARED_LAYOUT_NAME        = Pattern.compile("^Untitled-\\d+-shared-");

  private static final Pattern           SITE_LAYOUT_NAME          = Pattern.compile("^Untitled-\\d+-site-");

  /** Window of a section-template draft page: its storage id, then the template id */
  private static final Pattern           SECTION_DRAFT_NAME        = Pattern.compile("^Untitled-(\\d+)-sdraft-(\\d+)-");

  /** Section-template draft page: the template id, then the user */
  private static final Pattern           SECTION_DRAFT_PAGE_NAME   = Pattern.compile("^section_draft_(\\d+)_");

  private static final Pattern           NAME_STORAGE_ID           = Pattern.compile("^Untitled-(\\d*)-");

  private static final String            UNTITLED_PREFIX           = "Untitled-";

  private static final String            SITE_LAYOUT_MARKER        = "site-";

  private static final String            SHARED_LAYOUT_MARKER      = "shared-";

  private static final String            SECTION_DRAFT_MARKER      = "sdraft-";

  /**
   * Section-template editor draft page, named section_draft_TEMPLATE_USER in
   * the global site: CMSPortlet records it cut at _draft_, as global::section
   */
  private static final String            SECTION_DRAFT_PAGE_PREFIX = "section_draft_";

  private static final String            SECTION_DRAFT_PAGE_CUT    = "section";

  private static final String            GLOBAL_SITE               = "global";

  private static final int               MAX_KEPT_SETTING_NAMES    = 1000;

  private final CMSService               cmsService;

  private final LayoutService            layoutService;

  private final SpaceService             spaceService;

  private final UserACL                  userAcl;

  /**
   * Whether a window keeps a setting name generated for another storage id, by
   * type, storage id and name: the setting read and the page scan run once per
   * window and node; past {@value #MAX_KEPT_SETTING_NAMES} decisions, the map
   * is emptied, and a window is decided again.
   */
  private final Map<String, Boolean>     keptSettingNames          = new ConcurrentHashMap<>();

  public WindowKindServiceImpl(CMSService cmsService,
                               LayoutService layoutService,
                               SpaceService spaceService,
                               UserACL userAcl) {
    this.cmsService = cmsService;
    this.layoutService = layoutService;
    this.spaceService = spaceService;
    this.userAcl = userAcl;
  }

  @Override
  public boolean canEditSettings(String settingType, String settingName, String username) {
    if (StringUtils.isBlank(settingName) || !isNamedUser(username)) {
      return false;
    }
    CMSSetting setting = cmsService.getSetting(settingType, settingName);
    if (setting == null) {
      return false;
    }
    Identity identity = userAcl.getUserIdentity(username);
    if (identity == null) {
      return false;
    }
    if (isSharedLayoutWindow(settingName, setting.getPageReference())) {
      return userAcl.isAdministrator(identity);
    } else if (isSiteLayoutWindow(settingName, setting.getPageReference())) {
      return canEditSiteLayoutWindowSettings(getSiteKey(setting.getPageReference()), username);
    } else {
      return canEditPageWindowSettings(setting.getPageReference(), identity);
    }
  }

  @Override
  public boolean canEditPageWindowSettings(String pageReference, String username) {
    if (StringUtils.isBlank(pageReference) || !isNamedUser(username)) {
      return false;
    }
    Identity identity = userAcl.getUserIdentity(username);
    return identity != null && canEditPageWindowSettings(pageReference, identity);
  }

  @Override
  public boolean canEditSiteLayoutWindowSettings(SiteKey siteKey, String username) {
    if (siteKey == null || !isNamedUser(username)) {
      return false;
    }
    Identity identity = userAcl.getUserIdentity(username);
    PortalConfig portalConfig = identity == null ? null : layoutService.getPortalConfig(siteKey);
    return portalConfig != null && userAcl.hasEditPermission(portalConfig, identity);
  }

  @Override
  public boolean canViewSiteLayoutWindow(String pageReference, Identity identity) {
    SiteKey site = getSiteKey(pageReference);
    if (site == null || identity == null || IdentityConstants.ANONIM.equals(identity.getUserId())) {
      return false;
    }
    PortalConfig portalConfig = layoutService.getPortalConfig(site);
    return portalConfig != null && userAcl.hasAccessPermission(portalConfig, identity);
  }

  @Override
  public WindowKind getWindowKind(String settingName) {
    if (settingName == null) {
      return WindowKind.PAGE;
    } else if (SITE_LAYOUT_NAME.matcher(settingName).find()) {
      return WindowKind.SITE_LAYOUT;
    } else if (SHARED_LAYOUT_NAME.matcher(settingName).find()) {
      return WindowKind.SHARED_LAYOUT;
    } else if (SECTION_DRAFT_NAME.matcher(settingName).find()) {
      return WindowKind.SECTION_TEMPLATE_DRAFT;
    } else {
      return WindowKind.PAGE;
    }
  }

  @Override
  public boolean isSharedLayoutWindow(String settingName, String pageReference) {
    return settingName != null && SHARED_LAYOUT_NAME.matcher(settingName).find() || StringUtils.equals(pageReference, SHARED_LAYOUT_REFERENCE);
  }

  @Override
  public boolean isSiteLayoutWindow(String settingName, String pageReference) {
    return settingName != null && SITE_LAYOUT_NAME.matcher(settingName).find() && !isSectionTemplateDraft(pageReference);
  }

  @Override
  public String generateSettingName(String storageId, WindowKind windowKind) {
    String marker = switch (windowKind) {
    case SITE_LAYOUT -> SITE_LAYOUT_MARKER;
    case SHARED_LAYOUT -> SHARED_LAYOUT_MARKER;
    default -> "";
    };
    return UNTITLED_PREFIX + storageId + "-" + marker + UUID.randomUUID();
  }

  @Override
  public String generateSectionTemplateDraftSettingName(String storageId, long templateId) {
    return UNTITLED_PREFIX + storageId + "-" + SECTION_DRAFT_MARKER + templateId + "-" + UUID.randomUUID();
  }

  @Override
  public String generateSettingNameLike(String settingName) {
    Matcher storage = NAME_STORAGE_ID.matcher(StringUtils.defaultString(settingName));
    String storageId = storage.find() ? storage.group(1) : "";
    Matcher draft = SECTION_DRAFT_NAME.matcher(StringUtils.defaultString(settingName));
    if (draft.find()) {
      return generateSectionTemplateDraftSettingName(storageId, NumberUtils.toLong(draft.group(2), 0));
    }
    return generateSettingName(storageId, getWindowKind(settingName));
  }

  @Override
  public long getSectionTemplateId(String pageReference) {
    PageKey pageKey = StringUtils.isBlank(pageReference) ? null : getPageKey(pageReference);
    if (pageKey == null
        || pageKey.getSite().getType() != SiteType.PORTAL
        || !StringUtils.equals(pageKey.getSite().getName(), GLOBAL_SITE)) {
      return 0;
    }
    Matcher matcher = SECTION_DRAFT_PAGE_NAME.matcher(pageKey.getName());
    return matcher.find() ? NumberUtils.toLong(matcher.group(1), 0) : 0;
  }

  @Override
  public boolean isSectionTemplateDraftName(String settingName) {
    return settingName != null && SECTION_DRAFT_NAME.matcher(settingName).find();
  }

  @Override
  public String getSectionTemplateDraftStorageId(String settingName, long templateId) {
    Matcher matcher = settingName == null ? null : SECTION_DRAFT_NAME.matcher(settingName);
    return matcher != null
           && matcher.find()
           && templateId > 0
           && NumberUtils.toLong(matcher.group(2), 0) == templateId ? matcher.group(1) : null;
  }

  @Override
  public String getSectionTemplateDraftNamePattern(long templateId) {
    return UNTITLED_PREFIX + "%-" + SECTION_DRAFT_MARKER + templateId + "-%";
  }

  @Override
  public long getContextSpaceId(String settingName, String pageReference) {
    return isSharedLayoutWindow(settingName, pageReference) ? 0 : getSiteSpaceId(getSiteKey(pageReference));
  }

  @Override
  public boolean isContextDeleted(String settingName, String pageReference) {
    SiteKey site = getSiteKey(pageReference);
    if (site == null || isSharedLayoutWindow(settingName, pageReference)) {
      return false;
    } else if (site.getType() == SiteType.GROUP) {
      return StringUtils.startsWith(site.getName(), SpaceUtils.SPACE_GROUP_PREFIX)
             && spaceService.getSpaceByGroupId(site.getName()) == null;
    } else if (site.getType() == SiteType.PORTAL) {
      PortalConfig portalConfig = layoutService.getPortalConfig(site);
      String spaceId = portalConfig == null ? null : portalConfig.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID);
      return portalConfig == null || StringUtils.isNotBlank(spaceId) && spaceService.getSpaceById(spaceId) == null;
    } else {
      return false;
    }
  }

  @Override
  public String getSettingPageReference(String settingName, String pageReference, SiteKey layoutSite) {
    PageKey pageKey = layoutSite == null || settingName == null || !SITE_LAYOUT_NAME.matcher(settingName).find() ? null : getPageKey(pageReference);
    return pageKey == null ? pageReference : new PageKey(layoutSite, pageKey.getName()).format();
  }

  @Override
  public boolean keepsSettingName(String settingType,
                                  String settingName,
                                  String storageId,
                                  WindowKind windowKind,
                                  String pageReference,
                                  Supplier<Collection<String>> otherWindowNames) {
    if (getWindowKind(settingName) != windowKind) {
      // A name marked for another kind of window, or an unmarked one on a
      // site-layout or shared-layout window, as before this marker existed
      return false;
    } else if (StringUtils.startsWith(settingName, UNTITLED_PREFIX + storageId + "-")) {
      return true;
    } else if (windowKind == WindowKind.SHARED_LAYOUT || windowKind == WindowKind.SECTION_TEMPLATE_DRAFT) {
      // A section-template draft page is saved again, with new windows, at
      // each editing session: a name generated for another window is an
      // earlier session's
      return false;
    }
    String key = settingType + "/" + storageId + "/" + settingName;
    Boolean kept = keptSettingNames.get(key);
    if (kept == null) {
      kept = isSettingOfWindow(settingType, settingName, windowKind, pageReference, otherWindowNames);
      if (keptSettingNames.size() >= MAX_KEPT_SETTING_NAMES) {
        keptSettingNames.clear();
      }
      keptSettingNames.put(key, kept);
    }
    return kept;
  }

  private boolean isSettingOfWindow(String settingType,
                                    String settingName,
                                    WindowKind windowKind,
                                    String pageReference,
                                    Supplier<Collection<String>> otherWindowNames) {
    CMSSetting setting = cmsService.getSetting(settingType, settingName);
    if (setting == null) {
      return false;
    } else if (windowKind == WindowKind.SITE_LAYOUT) {
      SiteKey site = getSiteKey(pageReference);
      if (site == null || !site.equals(getSiteKey(setting.getPageReference()))) {
        return false;
      }
    } else if (!StringUtils.equals(setting.getPageReference(), pageReference)) {
      return false;
    }
    return !otherWindowNames.get().contains(settingName);
  }

  private static boolean isNamedUser(String username) {
    return StringUtils.isNotBlank(username) && !StringUtils.equals(username, IdentityConstants.ANONIM);
  }

  /**
   * @return the space owning a site: a space's own group site, or its public
   *         site, a portal site carrying the space's id; 0 for any other site,
   *         a site or space template included
   */
  private long getSiteSpaceId(SiteKey site) {
    Space space = null;
    if (site == null) {
      return 0;
    } else if (site.getType() == SiteType.GROUP) {
      space = spaceService.getSpaceByGroupId(site.getName());
    } else if (site.getType() == SiteType.PORTAL) {
      String spaceId = getPublicSiteSpaceId(site);
      space = StringUtils.isBlank(spaceId) ? null : spaceService.getSpaceById(spaceId);
    }
    return space == null ? 0 : space.getSpaceId();
  }

  /**
   * @return the id of the space whose public site a portal site is, null for
   *         any other portal site
   */
  private String getPublicSiteSpaceId(SiteKey site) {
    PortalConfig portalConfig = layoutService.getPortalConfig(site);
    return portalConfig == null ? null : portalConfig.getProperty(SpaceUtils.PUBLIC_SITE_SPACE_ID);
  }

  private SiteKey getSiteKey(String pageReference) {
    PageKey pageKey = getPageKey(pageReference);
    return pageKey == null ? null : pageKey.getSite();
  }

  private PageKey getPageKey(String pageReference) {
    try {
      return PageKey.parse(pageReference);
    } catch (RuntimeException e) {
      LOG.debug("Unable to parse page reference {}", pageReference, e);
      return null;
    }
  }

  /**
   * @return the page-window right of an identity on a page: administrators
   *         only on a section-template draft page, else the page-content right
   *         in the space owning the page's site, which a window rendered before
   *         that rule may not have recorded
   */
  private boolean canEditPageWindowSettings(String pageReference, Identity identity) {
    if (isSectionTemplateDraft(pageReference)) {
      return userAcl.isAdministrator(identity);
    }
    return cmsService.hasEditPermission(identity, pageReference, getSiteSpaceId(getSiteKey(pageReference)));
  }

  private boolean isSectionTemplateDraft(String pageReference) {
    try {
      PageKey pageKey = PageKey.parse(pageReference);
      return pageKey.getSite().getType() == SiteType.PORTAL
             && StringUtils.equals(pageKey.getSite().getName(), GLOBAL_SITE)
             && (StringUtils.equals(pageKey.getName(), SECTION_DRAFT_PAGE_CUT)
                 || StringUtils.startsWith(pageKey.getName(), SECTION_DRAFT_PAGE_PREFIX));
    } catch (RuntimeException e) {
      LOG.debug("Unable to parse page reference {}", pageReference, e);
      return false;
    }
  }

}
