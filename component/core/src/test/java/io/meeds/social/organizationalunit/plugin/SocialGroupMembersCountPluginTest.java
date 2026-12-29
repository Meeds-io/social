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
package io.meeds.social.organizationalunit.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.stereotype.Service;

import org.exoplatform.services.security.Identity;

import io.meeds.social.organizationalunit.service.OrganizationalUnitService;

@RunWith(MockitoJUnitRunner.class)
public class SocialGroupMembersCountPluginTest {

  @Mock
  private OrganizationalUnitService     organizationalUnitService;

  @InjectMocks
  private SocialGroupMembersCountPlugin membersCountPlugin;

  /**
   * The portal looks the counter up in the kernel container, which is given the
   * Spring services only
   */
  @Test
  public void testTheCounterIsASpringService() {
    assertNotNull(SocialGroupMembersCountPlugin.class.getAnnotation(Service.class));
  }

  @Test
  public void testTheCountsAreTheOnesOfTheService() {
    Identity identity = new Identity("john");
    List<String> groupIds = List.of("/organization/a");
    when(organizationalUnitService.countListableGroupMembers(groupIds, identity)).thenReturn(Map.of("/organization/a", 3L));

    assertEquals(Map.of("/organization/a", 3L), membersCountPlugin.countMembers(groupIds, identity));
  }

}
