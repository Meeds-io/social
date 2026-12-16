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
package io.meeds.social.welcome.plugin;

import java.util.Locale;
import java.util.ResourceBundle;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.plugin.HiddenApplicationPlugin;
import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * Lets each user hide a Welcome Message window whose editor allowed it
 */
@Service("welcomeMessageHiddenApplicationPlugin")
public class WelcomeMessageHiddenApplicationPlugin implements HiddenApplicationPlugin {

  /** Application type, and the type of the window's CMS setting */
  public static final String       APPLICATION_TYPE = "welcomeMessage";

  public static final String       BUNDLE_NAME      = "locale.portlet.WelcomeMessage";

  public static final String       TITLE_KEY        = "welcomeMessage.title";

  @Autowired
  private CMSService               cmsService;

  @Autowired
  @Lazy
  private HiddenApplicationService hiddenApplicationService;

  @Autowired
  private ResourceBundleService    resourceBundleService;

  @Override
  public String getApplicationType() {
    return APPLICATION_TYPE;
  }

  @Override
  public HiddenApplication getApplication(String name, String language) {
    CMSSetting setting = cmsService.getSetting(APPLICATION_TYPE, name);
    return setting == null ? null :
                           new HiddenApplication(APPLICATION_TYPE,
                                                 name,
                                                 getTitle(language),
                                                 setting.getPageReference(),
                                                 hiddenApplicationService.isHideAllowed(APPLICATION_TYPE, name));
  }

  @Override
  public boolean canView(String name, Identity identity) {
    return cmsService.hasAccessPermission(identity, APPLICATION_TYPE, name);
  }

  private String getTitle(String language) {
    Locale locale = StringUtils.isBlank(language) ? Locale.ENGLISH : Locale.forLanguageTag(language.replace('_', '-'));
    ResourceBundle bundle = resourceBundleService.getResourceBundle(BUNDLE_NAME, locale);
    return bundle != null && bundle.containsKey(TITLE_KEY) ? bundle.getString(TITLE_KEY) : null;
  }

}
