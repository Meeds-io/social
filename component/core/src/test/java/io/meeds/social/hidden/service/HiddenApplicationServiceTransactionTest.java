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

import java.util.UUID;

import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.api.event.EventManager;
import org.exoplatform.commons.api.persistence.DataInitializer;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.event.impl.EventManagerImpl;
import org.exoplatform.settings.jpa.JPASettingServiceImpl;
import org.exoplatform.settings.jpa.dao.SettingContextDAO;
import org.exoplatform.settings.jpa.dao.SettingScopeDAO;
import org.exoplatform.settings.jpa.dao.SettingsDAO;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;

/**
 * Allow hiding and the window's settings are saved in one transaction, on the
 * real database: a window write that fails rolls the option back
 */
public class HiddenApplicationServiceTransactionTest extends AbstractCoreTest {

  private static final String TYPE         = "transactionTestApp";

  private static final Scope  WINDOW_SCOPE = Scope.APPLICATION.id("TransactionTestWindow");

  private static final String USER         = "john";

  private JPASettingServiceImpl databaseSettings;

  private HiddenApplicationServiceImpl hiddenApplicationService;

  private String               name;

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
    assertNull(databaseSettings.get(Context.GLOBAL, WINDOW_SCOPE, name));
  }

  public void testAWindowWriteThatFailsKeepsTheOptionAndTheChoicesATurnOffCleared() {
    databaseSettings.set(Context.GLOBAL, HIDE_ALLOWED_SCOPE, TYPE + ":" + name, SettingValue.create(Boolean.TRUE.toString()));
    databaseSettings.set(Context.USER.id(USER), HIDDEN_APPLICATIONS_SCOPE, TYPE + ":" + name, SettingValue.create("123"));
    restartTransaction();
    end();
    try {
      assertThrows(IllegalStateException.class,
                   () -> hiddenApplicationService.setHideAllowed(TYPE, name, false, () -> {
                     throw new IllegalStateException("window write refused");
                   }));
    } finally {
      begin();
    }
    assertTrue(hiddenApplicationService.isHideAllowed(TYPE, name));
    assertTrue(hiddenApplicationService.isHidden(TYPE, name, USER));
  }

  public void testTheOptionAndTheWindowWriteCommitTogether() {
    end();
    try {
      hiddenApplicationService.setHideAllowed(TYPE, name, true, () -> writeWindow("on"));
    } finally {
      begin();
    }
    assertTrue(hiddenApplicationService.isHideAllowed(TYPE, name));
    assertNotNull(databaseSettings.get(Context.GLOBAL, WINDOW_SCOPE, name));
  }

  private void writeWindow(String value) {
    databaseSettings.set(Context.GLOBAL, WINDOW_SCOPE, name, SettingValue.create(value));
  }

}
