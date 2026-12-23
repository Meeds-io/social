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
package io.meeds.social.hidden.service;

import static io.meeds.social.hidden.service.HiddenApplicationServiceImpl.HIDDEN_APPLICATIONS_SCOPE;
import static io.meeds.social.hidden.service.HiddenApplicationServiceImpl.HIDE_ALLOWED_SCOPE;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.api.event.EventManager;
import org.exoplatform.commons.api.persistence.DataInitializer;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.event.impl.EventManagerImpl;
import org.exoplatform.component.test.ConfigurationUnit;
import org.exoplatform.component.test.ConfiguredBy;
import org.exoplatform.component.test.ContainerScope;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.settings.jpa.JPASettingServiceImpl;
import org.exoplatform.settings.jpa.dao.SettingContextDAO;
import org.exoplatform.settings.jpa.dao.SettingScopeDAO;
import org.exoplatform.settings.jpa.dao.SettingsDAO;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;

/**
 * Allow hiding and the window's settings are saved in one transaction, on the
 * real database: a window written through the layout service and a write that
 * fails roll back together. The three saves of the option share this path.
 */
@ConfiguredBy({
  @ConfigurationUnit(scope = ContainerScope.ROOT, path = "conf/configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.ROOT, path = "conf/exo.social.component.core-local-root-configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/portal/configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/exo.social.component.core-local-configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/social.component.core-local-portal-configuration.xml"),
  @ConfigurationUnit(scope = ContainerScope.PORTAL, path = "conf/exo.portal.component.portal-configuration-local.xml"),
})
public class HiddenApplicationServiceTransactionTest extends AbstractCoreTest {

  private static final String TYPE         = "transactionTestApp";

  private static final String SITE         = "hidingTransactionTest";

  private static final String PREFERENCE   = "settings";

  private static final String USER         = "john";

  private JPASettingServiceImpl databaseSettings;

  private HiddenApplicationServiceImpl hiddenApplicationService;

  private String               name;

  private LayoutService        layoutService;

  private PersistentApplicationState window;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    databaseSettings = new JPASettingServiceImpl(new SettingsDAO(),
                                                 new SettingContextDAO(),
                                                 new SettingScopeDAO(),
                                                 (EventManagerImpl) getService(EventManager.class),
                                                 getService(DataInitializer.class));
    hiddenApplicationService = new HiddenApplicationServiceImpl();
    ReflectionTestUtils.setField(hiddenApplicationService, "settingService", databaseSettings);
    name = "window-" + UUID.randomUUID();
    layoutService = getService(LayoutService.class);
    window = new PersistentApplicationState(createWindow());
    writeWindow("before");
    restartTransaction();
  }

  public void testAWindowWriteThatFailsRollsBackTheOptionTurnedOn() {
    // the save begins its own transaction, as it does in a request
    end();
    try {
      assertThrows(IllegalStateException.class,
                   () -> hiddenApplicationService.setHideAllowed(TYPE, name, true, () -> {
                     writeWindow("on");
                     throw new IllegalStateException("window write refused");
                   }));
    } finally {
      begin();
    }
    assertFalse(hiddenApplicationService.isHideAllowed(TYPE, name));
    assertEquals("before", readWindow());
  }

  public void testAWindowWriteThatFailsKeepsTheOptionAndTheChoicesATurnOffCleared() {
    databaseSettings.set(Context.GLOBAL, HIDE_ALLOWED_SCOPE, TYPE + ":" + name, SettingValue.create(Boolean.TRUE.toString()));
    databaseSettings.set(Context.USER.id(USER), HIDDEN_APPLICATIONS_SCOPE, TYPE + ":" + name, SettingValue.create("123"));
    restartTransaction();
    end();
    try {
      assertThrows(IllegalStateException.class,
                   () -> hiddenApplicationService.setHideAllowed(TYPE, name, false, () -> {
                     writeWindow("off");
                     throw new IllegalStateException("window write refused");
                   }));
    } finally {
      begin();
    }
    assertTrue(hiddenApplicationService.isHideAllowed(TYPE, name));
    assertTrue(hiddenApplicationService.isHidden(TYPE, name, USER));
    assertEquals("before", readWindow());
  }

  public void testTheOptionAndTheWindowWriteCommitTogether() {
    end();
    try {
      hiddenApplicationService.setHideAllowed(TYPE, name, true, () -> writeWindow("on"));
    } finally {
      begin();
    }
    assertTrue(hiddenApplicationService.isHideAllowed(TYPE, name));
    assertEquals("on", readWindow());
  }

  /** A page of its own: the imported test pages are changed by other tests of the suite */
  private String createWindow() {
    if (layoutService.getPortalConfig(SITE) == null) {
      PortalConfig site = new PortalConfig(PortalConfig.PORTAL_TYPE, SITE);
      site.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(site);
    }
    String pageName = "page-" + UUID.randomUUID();
    PageKey pageKey = new PageKey(PortalConfig.PORTAL_TYPE, SITE, pageName);
    layoutService.save(new PageContext(pageKey, new PageState(pageName, null, false, null, List.of(UserACL.EVERYONE), null)));
    Page page = layoutService.getPage(pageKey);
    Application application = Application.createPortletApplication();
    application.setState(new TransientApplicationState("social-portlet/BannerPortlet"));
    page.setChildren(new ArrayList<>(List.of(application)));
    layoutService.save(page);
    return ((Application) layoutService.getPage(pageKey).getChildren().get(0)).getStorageId();
  }

  private void writeWindow(String value) {
    Portlet preferences = layoutService.load(window);
    if (preferences == null) {
      preferences = new Portlet();
    }
    preferences.setValue(PREFERENCE, value);
    layoutService.save(window, preferences);
  }

  private String readWindow() {
    Portlet preferences = layoutService.load(window);
    return preferences == null ? null : preferences.getValue(PREFERENCE);
  }

}
