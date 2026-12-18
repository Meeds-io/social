/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.StampedLock;

import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.ReadOnlyException;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.api.portlet.GenericDispatchedViewPortlet;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.portal.UIPortal;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;

public class CMSPortlet extends GenericDispatchedViewPortlet {

  public static final String                DATA_INIT_PREFERENCE_NAME = "data.init";

  public static final String                NAME                      = "name";

  private static final String               PREFIX_UNTITLED_NAME = "Untitled";

  // How the layout addon names a user's draft of a site: <type>_<name>_draft_<user>
  private static final String               DRAFT_SITE_MARKER    = "_draft_";

  private static final StampedLock          LOCK                 = new StampedLock();

  private static final Map<String, Boolean> INITIALIZED          = new ConcurrentHashMap<>();

  private static final Log                  LOG                  = ExoLogger.getLogger(CMSPortlet.class);

  protected String                          contentType;

  private CMSService                        cmsService;

  private WindowKindService                 windowKindService;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    contentType = config.getInitParameter("content-type");
  }

  @Override
  public void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    String name = getOrCreateSettingName(request.getPreferences());
    request.setAttribute("canEdit", canEdit(name, getCurrentAclIdentity()));
    request.setAttribute("settingName", name);
    setViewRequestAttributes(name, request, response);
    super.doView(request, response);
  }

  /**
   * Saves associated portlet setting unique identifier (name) in specific
   * Portlet associated API store with the associated page reference
   * 
   * @param name Setting Name
   * @param pageReference {@link PageKey} identifier of current page where the
   *          application is instantiated
   * @param spaceId Space where the page is displayed
   */
  protected void saveSettingName(String name, String pageReference, long spaceId) {
    storeSettingName(name, pageReference, spaceId);
  }

  private void storeSettingName(String name, String pageReference, long spaceId) {
    String identityId = Utils.getViewerIdentityId();
    long stamp = -1;
    try {
      stamp = LOCK.tryWriteLock(2, TimeUnit.SECONDS);
    } catch (Exception e) { // NOSONAR
      LOG.debug("Unable to acquire lock before saving setting", e);
    }
    try {
      if (identityId == null) {
        identityId = getSuperUserIdentityId();
      }
      getCmsService().saveSettingName(contentType,
                                      name,
                                      pageReference,
                                      spaceId,
                                      identityId == null ? 0l : Long.parseLong(identityId));
    } catch (ObjectAlreadyExistsException e) {
      LOG.debug("CMS Setting {}/{} already exists", contentType, name, e);
    } finally {
      INITIALIZED.remove(name);
      if (stamp >= 0) {
        LOCK.unlock(stamp);
      }
    }
  }

  /**
   * Checks whether the setting name exists or not in internal Portlet API store
   * 
   * @param name Setting Name
   * @return true if exists else false
   */
  protected boolean isSettingNameExists(String name) {
    return getCmsService().isSettingNameExists(contentType, name);
  }

  /**
   * @param name Setting Name
   * @param userAclIdentity Current User {@link Identity}
   * @return true if Setting Type and Name are editable by current user, else
   *         false
   */
  protected boolean canEdit(String name, Identity userAclIdentity) {
    return getCmsService().hasEditPermission(getCurrentAclIdentity(), contentType, name);
  }

  /**
   * Creates a setting for a window that shares its one with another window, as
   * a draft does with the live one. The same users can edit both: the page is
   * the one of the current setting, never the one the window renders under
   *
   * @param name current Setting Name
   * @return the name of the new setting
   */
  protected String duplicateSetting(String name) {
    CMSSetting setting = getCmsService().getSetting(contentType, name);
    if (setting == null) {
      throw new IllegalStateException(String.format("CMS Setting %s/%s doesn't exist", contentType, name));
    }
    String newName = generateDuplicateName(name);
    // As recorded for the current setting, not decided again from where the window renders
    storeSettingName(newName, setting.getPageReference(), setting.getSpaceId());
    return newName;
  }

  /**
   * @param name Setting Name of the window that gets a duplicate
   * @return a new setting name for the duplicate, kind of window included
   */
  protected String generateDuplicateName(String name) {
    return generateRandomId();
  }

  /**
   * @param uiPortlet the rendered window
   * @return where a window is placed: a page window has a page ancestor, a
   *         site-layout window a site one only, a shared-layout window neither
   */
  protected WindowKind getWindowKind(UIPortlet uiPortlet) {
    UIPage uiPage = uiPortlet.getAncestorOfType(UIPage.class);
    if (uiPage != null) {
      return getWindowKindService().getSectionTemplateId(uiPage.getPageId()) > 0 ? WindowKind.SECTION_TEMPLATE_DRAFT :
                                                                                 WindowKind.PAGE;
    } else if (uiPortlet.getAncestorOfType(UIPortal.class) != null) {
      return WindowKind.SITE_LAYOUT;
    } else {
      return WindowKind.SHARED_LAYOUT;
    }
  }

  /**
   * @param uiPortlet the rendered window, with a storage id
   * @return a new setting name for the window, marked for its kind, that no
   *         setting holds yet
   */
  protected String generateKindSettingName(UIPortlet uiPortlet) {
    WindowKindService kindService = getWindowKindService();
    WindowKind windowKind = getWindowKind(uiPortlet);
    String draftPageId = windowKind == WindowKind.SECTION_TEMPLATE_DRAFT ? getPageId(uiPortlet) : null;
    long sectionTemplateId = draftPageId == null ? 0 : kindService.getSectionTemplateId(draftPageId);
    String name;
    do {
      name = sectionTemplateId > 0 ?
                                   kindService.generateSectionTemplateDraftSettingName(uiPortlet.getStorageId(),
                                                                                       sectionTemplateId) :
                                   kindService.generateSettingName(uiPortlet.getStorageId(), windowKind);
    } while (isSettingNameExists(name));
    return name;
  }

  /**
   * @param name Setting Name of the rendered window
   * @param pageReference the page the window is rendered on, as CMSPortlet
   *          records it
   * @param uiPortlet the rendered window, null when unknown
   * @return the page reference the window's setting records: the shared-layout
   *         reference for a shared-layout window, the draft page itself for a
   *         section-template draft window, the rendered page's name on the
   *         site whose layout holds a site-layout window, else the rendered
   *         page
   */
  protected String getKindPageReference(String name, String pageReference, UIPortlet uiPortlet) {
    WindowKind windowKind = uiPortlet == null ? null : getWindowKind(uiPortlet);
    if (windowKind == WindowKind.SHARED_LAYOUT) {
      return WindowKindService.SHARED_LAYOUT_REFERENCE;
    }
    // The draft page itself, which CMSPortlet would cut at _draft_ into
    // global::section: its name tells the template and the administrator
    String draftPageId = windowKind == WindowKind.SECTION_TEMPLATE_DRAFT ? getPageId(uiPortlet) : null;
    return draftPageId == null ? getWindowKindService().getSettingPageReference(name, pageReference, getLayoutSiteKey()) :
                               draftPageId;
  }

  private static String getPageId(UIPortlet uiPortlet) {
    UIPage uiPage = uiPortlet.getAncestorOfType(UIPage.class);
    return uiPage == null ? null : uiPage.getPageId();
  }

  /**
   * @return the site whose layout holds the site-layout windows of the
   *         request: portal renders a displayed site with the meta portal's
   *         layout, any other site with its own
   */
  protected SiteKey getLayoutSiteKey() {
    PortalRequestContext requestContext = Util.getPortalRequestContext();
    if (requestContext == null) {
      return null;
    }
    PortalConfig portalConfig = requestContext.getPortalConfig();
    if (portalConfig != null && portalConfig.isDisplayed()) {
      return SiteKey.portal(requestContext.getMetaPortal());
    }
    return getLiveSiteKey(requestContext.getSiteKey());
  }

  /**
   * @param siteKey a rendered site
   * @return the live site behind a draft site, so that a window first rendered
   *         in a draft records the site it is published to; else the site
   */
  protected static SiteKey getLiveSiteKey(SiteKey siteKey) {
    if (siteKey == null || siteKey.getType() != SiteType.DRAFT) {
      return siteKey;
    }
    String draftName = siteKey.getName();
    int typeEnd = draftName.indexOf('_');
    int nameEnd = draftName.lastIndexOf(DRAFT_SITE_MARKER);
    if (typeEnd <= 0 || nameEnd <= typeEnd) {
      return siteKey;
    }
    try {
      SiteType siteType = SiteType.valueOf(draftName.substring(0, typeEnd).toUpperCase());
      return siteType == SiteType.DRAFT ? siteKey : new SiteKey(siteType, draftName.substring(typeEnd + 1, nameEnd));
    } catch (IllegalArgumentException _) {
      return siteKey;
    }
  }

  /**
   * Gives a window its own setting name when its preferences carry one it
   * must not keep, another window's or a forged one, so that it never gets
   * the right of another place. Nothing is written on a draft site, nor for a
   * window without a storage id or outside a page. To call before the setting
   * name is read, on the request preferences.
   *
   * @param preferences the request preferences of the window
   * @throws PortletException when the preferences can't be changed
   */
  protected void checkSettingName(PortletPreferences preferences) throws PortletException {
    String name = preferences.getValue(NAME, null);
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    UIPage uiPage = Util.getUIPage();
    if (StringUtils.isBlank(name)
        || uiPortlet == null
        || StringUtils.isBlank(uiPortlet.getStorageId())
        || uiPage == null
        || isDraftSite()) {
      return;
    }
    WindowKind windowKind = getWindowKind(uiPortlet);
    String pageReference = getWindowKindService().getSettingPageReference(name, getPageReference(uiPage), getLayoutSiteKey());
    if (!getWindowKindService().keepsSettingName(contentType,
                                                 name,
                                                 uiPortlet.getStorageId(),
                                                 windowKind,
                                                 pageReference,
                                                 () -> getOtherWindowNames(uiPortlet, uiPage, windowKind))) {
      String newName = generateKindSettingName(uiPortlet);
      savePreference(NAME, newName);
      try {
        preferences.setValue(NAME, newName);
      } catch (ReadOnlyException e) {
        throw new PortletException("Unable to rename the setting of the window", e);
      }
    }
  }

  protected boolean isDraftSite() {
    PortalRequestContext requestContext = Util.getPortalRequestContext();
    return requestContext != null && requestContext.isDraftSite();
  }

  protected WindowKindService getWindowKindService() {
    if (windowKindService == null) {
      windowKindService = Objects.requireNonNull(ExoContainerContext.getService(WindowKindService.class),
                                                 "WindowKindService is not available");
    }
    return windowKindService;
  }

  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    // No default behavior
  }

  protected void preSettingInit(PortletPreferences preferences, String name) {
    // No default behavior
  }

  protected void postSettingInit(PortletPreferences preferences, String name) {
    // No default behavior
  }

  protected void savePreference(String name, String value) {
    String storageId = UIPortlet.getCurrentUIPortlet().getStorageId();
    LayoutService layoutService = ExoContainerContext.getService(LayoutService.class);
    Application applicationModel = layoutService.getApplicationModel(storageId);
    ApplicationState state = applicationModel.getState();
    Portlet prefs = layoutService.load(state);
    prefs.setValue(name, value);
    layoutService.save(state, prefs);
  }

  protected String generateRandomId() {
    String storageId = UIPortlet.getCurrentUIPortlet() == null ? "" : UIPortlet.getCurrentUIPortlet().getStorageId();
    String name;
    do {
      name = PREFIX_UNTITLED_NAME + "-" + storageId + "-" + UUID.randomUUID().toString();
    } while (isSettingNameExists(name));
    return name;
  }

  private String getOrCreateSettingName(PortletPreferences preferences) {
    String name = preferences.getValue(NAME, null);
    if (!isInitialized(name)) {
      if (name == null) {
        name = generateRandomId();
        // In view mode, can't use preferences.store()
        // Thus use storageId
        savePreference(NAME, name);
      }
      preSettingInit(preferences, name);
      String pageReference = getCurrentPageReference();
      if (StringUtils.contains(pageReference, "_draft_")) {
        pageReference = pageReference.split("_draft_")[0];
      }
      saveSettingName(name, pageReference, getCurrentSpaceId());
      postSettingInit(preferences, name);
    }
    return name;
  }

  private boolean isInitialized(String name) {
    if (StringUtils.isBlank(name)) {
      return false;
    } else {
      return INITIALIZED.computeIfAbsent(name, this::isSettingNameExists);
    }
  }

  private CMSService getCmsService() {
    if (cmsService == null) {
      cmsService = ExoContainerContext.getService(CMSService.class);
    }
    return cmsService;
  }

  private String getSuperUserIdentityId() {
    UserACL userAcl = ExoContainerContext.getService(UserACL.class);
    IdentityManager identityManager = ExoContainerContext.getService(IdentityManager.class);
    String superUser = userAcl.getSuperUser();
    return identityManager.getOrCreateUserIdentity(superUser).getId();
  }

  private Identity getCurrentAclIdentity() {
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null ? null : conversationState.getIdentity();
  }

  private String getCurrentPageReference() {
    return Util.getUIPage().getPageId();
  }

  private String getPageReference(UIPage uiPage) {
    String pageReference = uiPage.getPageId();
    return StringUtils.contains(pageReference, DRAFT_SITE_MARKER) ? pageReference.split(DRAFT_SITE_MARKER)[0] : pageReference;
  }

  /**
   * @return the setting names of the other windows of the page, and of the
   *         site for a site-layout window
   */
  private Collection<String> getOtherWindowNames(UIPortlet uiPortlet, UIPage uiPage, WindowKind windowKind) {
    List<UIPortlet> windows = new ArrayList<>();
    if (windowKind == WindowKind.SITE_LAYOUT) {
      UIPortal uiPortal = Util.getUIPortal();
      if (uiPortal != null) {
        uiPortal.findComponentOfType(windows, UIPortlet.class);
      }
    }
    uiPage.findComponentOfType(windows, UIPortlet.class);
    return windows.stream()
                  .filter(window -> !StringUtils.equals(window.getStorageId(), uiPortlet.getStorageId()))
                  .map(this::getWindowSettingName)
                  .filter(Objects::nonNull)
                  .toList();
  }

  private String getWindowSettingName(UIPortlet window) {
    try {
      return window.getPreferences().getValue(NAME);
    } catch (Exception e) {
      LOG.debug("Unable to read the preferences of window {}", window.getStorageId(), e);
      return null;
    }
  }

  private long getCurrentSpaceId() {
    Space space = SpaceUtils.getSpaceByContext();
    String spaceId = space == null ? null : space.getId();
    return spaceId == null ? 0l : Long.parseLong(spaceId);
  }

}
