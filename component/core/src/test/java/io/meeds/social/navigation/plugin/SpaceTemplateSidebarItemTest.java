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
package io.meeds.social.navigation.plugin;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Locale;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import io.meeds.portal.navigation.constant.SidebarItemType;
import io.meeds.portal.navigation.model.SidebarItem;
import io.meeds.social.space.template.model.SpaceTemplate;
import io.meeds.social.space.template.service.SpaceTemplateService;

@RunWith(MockitoJUnitRunner.class)
public class SpaceTemplateSidebarItemTest {

  @Mock
  private SpaceTemplateService       spaceTemplateService;

  @InjectMocks
  private SpaceTemplateSidebarPlugin plugin;

  @Test
  public void theItemReadsTheNameAndTheIconOfTheTemplateOnly() {
    SpaceTemplate spaceTemplate = new SpaceTemplate();
    spaceTemplate.setId(2l);
    spaceTemplate.setName("Project");
    spaceTemplate.setIcon("fa-star");
    when(spaceTemplateService.getSpaceTemplate(2l)).thenReturn(spaceTemplate);
    when(spaceTemplateService.getSpaceTemplateName(2l, Locale.FRENCH)).thenReturn("Projet");
    SidebarItem item = new SidebarItem(SidebarItemType.SPACE_TEMPLATE);
    item.setProperties(Map.of("spaceTemplateId", "2", "limit", "0"));

    plugin.resolveProperties(item, "john", Locale.FRENCH);

    assertEquals("Projet", item.getName());
    assertEquals("fa-star", item.getIcon());
    // The translated texts and the banner of the template are read by this method
    verify(spaceTemplateService, never()).getSpaceTemplate(anyLong(), any(), anyBoolean());
  }

}
