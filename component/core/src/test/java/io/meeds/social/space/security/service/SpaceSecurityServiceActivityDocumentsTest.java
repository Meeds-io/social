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
package io.meeds.social.space.security.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.context.ApplicationContext;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.space.security.exception.ActivityAttachmentRefusedException;
import io.meeds.social.space.security.exception.ActivityDocumentsCheckFailedException;
import io.meeds.social.space.security.plugin.ActivityDocumentsGuardPlugin;
import io.meeds.social.space.template.service.SpaceTemplateService;
import io.meeds.social.space.template.storage.SpaceTemplateStorage;

@RunWith(MockitoJUnitRunner.class)
public class SpaceSecurityServiceActivityDocumentsTest {

  @Mock
  private SpaceStorage                 spaceStorage;

  @Mock
  private SpaceTemplateStorage         spaceTemplateStorage;

  @Mock
  private SpaceTemplateService         spaceTemplateService;

  @Mock
  private SpaceService                 spaceService;

  @Mock
  private UserACL                      userAcl;

  @Mock
  private ApplicationContext           applicationContext;

  @Mock
  private ActivityDocumentsGuardPlugin firstPlugin;

  @Mock
  private ActivityDocumentsGuardPlugin secondPlugin;

  private SpaceSecurityServiceImpl     spaceSecurityService;

  private final Identity               streamOwner = new Identity("space", "team");

  private final ExoSocialActivity      activity    = new ExoSocialActivityImpl();

  private final ExoSocialActivity      stored      = new ExoSocialActivityImpl();

  @Before
  public void setUp() {
    spaceSecurityService = new SpaceSecurityServiceImpl(spaceStorage,
                                                        spaceTemplateStorage,
                                                        spaceTemplateService,
                                                        spaceService,
                                                        userAcl);
    spaceSecurityService.setApplicationContext(applicationContext);
  }

  @Test
  public void everyPluginIsAskedWithTheStreamTheActivityAndItsStoredVersion() {
    when(applicationContext.getBeansOfType(ActivityDocumentsGuardPlugin.class)).thenReturn(plugins());

    spaceSecurityService.checkActivityDocuments(streamOwner, activity, stored);

    verify(firstPlugin).checkActivityDocuments(streamOwner, activity, stored);
    verify(secondPlugin).checkActivityDocuments(streamOwner, activity, stored);
  }

  @Test
  public void aPluginRefusalReachesTheCallerUnwrapped() {
    when(applicationContext.getBeansOfType(ActivityDocumentsGuardPlugin.class)).thenReturn(plugins());
    ActivityAttachmentRefusedException refusal =
                                               new ActivityAttachmentRefusedException(ActivityAttachmentRefusedException.KEPT_INSIDE_ATTACH,
                                                                                      2L,
                                                                                      "documentId",
                                                                                      ActivityAttachmentRefusedException.ATTACH_ACTION);
    doThrow(refusal).when(firstPlugin).checkActivityDocuments(streamOwner, activity, null);

    ActivityAttachmentRefusedException thrown =
                                              assertThrows(ActivityAttachmentRefusedException.class,
                                                           () -> spaceSecurityService.checkActivityDocuments(streamOwner,
                                                                                                             activity,
                                                                                                             null));

    assertSame(refusal, thrown);
    verify(secondPlugin, never()).checkActivityDocuments(streamOwner, activity, null);
  }

  /**
   * A plugin that fails otherwise than by a refusal, as a bridged bean whose
   * target cannot be resolved does, refuses the activity with the failure
   * named, and the plugins after it are not asked (TR-S1: fails closed).
   * Mutants: the failure let through (fails open), the failure rethrown
   * unnamed; the refusal wrapped is killed by the test above.
   */
  @Test
  public void aFailingPluginStopsTheActivityWithTheCheckFailure() {
    when(applicationContext.getBeansOfType(ActivityDocumentsGuardPlugin.class)).thenReturn(plugins());
    IllegalStateException failure = new IllegalStateException("No shared bean found");
    doThrow(failure).when(firstPlugin).checkActivityDocuments(streamOwner, activity, stored);

    ActivityDocumentsCheckFailedException thrown =
                                                 assertThrows(ActivityDocumentsCheckFailedException.class,
                                                              () -> spaceSecurityService.checkActivityDocuments(streamOwner,
                                                                                                                activity,
                                                                                                                stored));

    assertSame(failure, thrown.getCause());
    assertEquals(ActivityDocumentsCheckFailedException.MESSAGE_CODE, thrown.getMessageCode());
    verify(secondPlugin, never()).checkActivityDocuments(streamOwner, activity, stored);
  }

  private Map<String, ActivityDocumentsGuardPlugin> plugins() {
    Map<String, ActivityDocumentsGuardPlugin> plugins = new LinkedHashMap<>();
    plugins.put("first", firstPlugin);
    plugins.put("second", secondPlugin);
    return plugins;
  }

}
