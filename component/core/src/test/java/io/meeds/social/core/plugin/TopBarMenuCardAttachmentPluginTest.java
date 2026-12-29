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
package io.meeds.social.core.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.portal.mop.plugin.SiteAclPlugin;

@RunWith(MockitoJUnitRunner.Silent.class)
public class TopBarMenuCardAttachmentPluginTest {

  private static final String            CARD   = "123:menu:solutions";

  private final TopBarMenuCardAttachmentPlugin plugin = new TopBarMenuCardAttachmentPlugin();

  @Mock
  private IdentityManager                identityManager;

  @Mock
  private SpaceService                   spaceService;

  @Mock
  private LayoutService                  layoutService;

  @Mock
  private UserACL                        userAcl;

  @Mock
  private AttachmentService              attachmentService;

  @Mock
  private Identity                       user;

  @Before
  public void setUp() {
    ReflectionTestUtils.setField(plugin, "layoutService", layoutService);
    ReflectionTestUtils.setField(plugin, "identityManager", identityManager);
    ReflectionTestUtils.setField(plugin, "spaceService", spaceService);
    ReflectionTestUtils.setField(plugin, "userAcl", userAcl);
    ReflectionTestUtils.setField(plugin, "attachmentService", attachmentService);
    plugin.init();
  }

  @Test
  public void testRegistersItsOwnType() {
    verify(attachmentService).addPlugin(plugin);
    assertEquals("topBarMenuCard", plugin.getObjectType());
  }

  @Test
  public void testRightsAreTheSites() throws Exception {
    assertFalse(plugin.hasAccessPermission(user, CARD));
    assertFalse(plugin.hasEditPermission(user, CARD));
    when(userAcl.hasAccessPermission(SiteAclPlugin.OBJECT_TYPE, "123", user)).thenReturn(true);
    assertTrue(plugin.hasAccessPermission(user, CARD));
    assertFalse(plugin.hasEditPermission(user, CARD));
    when(userAcl.hasEditPermission(SiteAclPlugin.OBJECT_TYPE, "123", user)).thenReturn(true);
    assertTrue(plugin.hasEditPermission(user, CARD));
  }

  @Test
  public void testAnIdThatNamesNoCardIsNotFound() {
    for (String objectId : new String[] { "123", "123:menu", "a:menu:solutions", ":menu:solutions", "" }) {
      assertThrows(ObjectNotFoundException.class, () -> plugin.hasAccessPermission(user, objectId));
      assertThrows(ObjectNotFoundException.class, () -> plugin.hasEditPermission(user, objectId));
    }
    assertFalse(plugin.isPublic("a:menu:solutions"));
  }

  @Test
  public void testSpaceSiteCardsBelongToTheSpace() throws Exception {
    site(PortalConfig.GROUP_TYPE, "/spaces/demo", "*:/spaces/demo");
    Space space = new Space();
    space.setId("55");
    when(spaceService.getSpaceByGroupId("/spaces/demo")).thenReturn(space);
    assertEquals(55l, plugin.getSpaceId(CARD));
    site(PortalConfig.PORTAL_TYPE, "public", UserACL.EVERYONE);
    assertEquals(0l, plugin.getSpaceId(CARD));
    assertEquals(0l, plugin.getAudienceId(CARD));
  }

  @Test
  public void testOnlyASiteOnlineAndOpenToEveryoneIsPublic() {
    assertFalse(plugin.isPublic(CARD));
    site(PortalConfig.PORTAL_TYPE, "public", UserACL.EVERYONE);
    assertTrue(plugin.isPublic(CARD));
    site(PortalConfig.GROUP_TYPE, "/platform/users", UserACL.EVERYONE);
    assertTrue(plugin.isPublic(CARD));
    site(PortalConfig.PORTAL_TYPE, "intranet", "*:/platform/users");
    assertFalse(plugin.isPublic(CARD));
    for (String type : new String[] { PortalConfig.DRAFT, PortalConfig.USER_TYPE, PortalConfig.PORTAL_TEMPLATE, PortalConfig.GROUP_TEMPLATE }) {
      site(type, "other", UserACL.EVERYONE);
      assertFalse(type, plugin.isPublic(CARD));
    }
  }

  private void site(String type, String name, String accessPermission) {
    PortalConfig site = new PortalConfig(type, name);
    site.setAccessPermissions(new String[] { accessPermission });
    when(layoutService.getPortalConfig(123l)).thenReturn(site);
  }

}
