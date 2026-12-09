/*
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
package io.meeds.social.upgrade;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.commons.upgrade.UpgradePluginExecutionContext;
import org.exoplatform.commons.upgrade.UpgradeProductPlugin;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileIndexingServiceConnector;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;

@RunWith(MockitoJUnitRunner.class)
public class ProfileEmailShownReindexUpgradePluginTest {

  private static final int                      BATCH_SIZE = 250;

  @Mock
  private IdentityDAO                           identityDAO;

  @Mock
  private IdentityManager                       identityManager;

  @Mock
  private IndexingService                       indexingService;

  private ProfileEmailShownReindexUpgradePlugin plugin;

  @Before
  public void setUp() {
    InitParams initParams = new InitParams();
    ValueParam productGroupId = new ValueParam();
    productGroupId.setName(UpgradeProductPlugin.PRODUCT_GROUP_ID);
    productGroupId.setValue("org.exoplatform.social");
    initParams.addParameter(productGroupId);
    ValueParam executeOnce = new ValueParam();
    executeOnce.setName(UpgradeProductPlugin.UPGRADE_PLUGIN_EXECUTE_ONCE_PARAMETER);
    executeOnce.setValue("true");
    initParams.addParameter(executeOnce);
    plugin = new ProfileEmailShownReindexUpgradePlugin(initParams, identityDAO, identityManager, indexingService);
  }

  @Test
  public void testReindexesEveryEnabledUserAcrossTheBatches() {
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 0, BATCH_SIZE)).thenReturn(List.of(1L, 2L, 3L));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 3L, BATCH_SIZE)).thenReturn(List.of(4L, 6L, 7L));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 7L, BATCH_SIZE)).thenReturn(List.of());
    // 2: disabled, its profile is not in the index; 4: deleted; 6: unknown
    when(identityManager.getIdentity(1L)).thenReturn(identity("1", true, false));
    when(identityManager.getIdentity(2L)).thenReturn(identity("2", false, false));
    when(identityManager.getIdentity(3L)).thenReturn(identity("3", true, false));
    when(identityManager.getIdentity(4L)).thenReturn(identity("4", true, true));
    when(identityManager.getIdentity(6L)).thenReturn(null);
    when(identityManager.getIdentity(7L)).thenReturn(identity("7", true, false));

    plugin.processUpgrade("7.2.0", "7.3.0");

    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "1");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "3");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "7");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "2");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "4");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "6");
  }

  @Test
  public void testFailurePropagatesSoThatTheUpgradeIsAttemptedAgain() {
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 0, BATCH_SIZE)).thenThrow(new RuntimeException("store error"));

    assertThrows(IllegalStateException.class, () -> plugin.processUpgrade("7.2.0", "7.3.0"));
  }

  @Test
  public void testRunsOnceOnly() {
    assertTrue(plugin.shouldProceedToUpgrade("7.3.0", "7.2.0", null));
    assertTrue(plugin.shouldProceedToUpgrade("7.3.0", "7.2.0", executions(0)));
    assertFalse(plugin.shouldProceedToUpgrade("7.3.0", "7.2.0", executions(1)));
  }

  private static UpgradePluginExecutionContext executions(int count) {
    return new UpgradePluginExecutionContext("7.2.0", count);
  }

  private static Identity identity(String id, boolean enabled, boolean deleted) {
    Identity identity = new Identity(id);
    identity.setEnable(enabled);
    identity.setDeleted(deleted);
    return identity;
  }

}
