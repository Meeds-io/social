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
package io.meeds.social.search.model;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Test;

import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

public class SearchFieldSpaceTest {

  private static final String USERNAME     = "mary";

  private final SpaceService  spaceService = mock(SpaceService.class);

  @Test
  public void shouldGiveOnlyTheSpacesTheUserIsAMemberOf() {
    Space legal = mockSpace(48, "legal", "Legal");
    Space hr = mockSpace(12, "hr", "HR");
    mockSpace(30, "secret", "Secret project");
    when(spaceService.isMember(legal, USERNAME)).thenReturn(true);
    when(spaceService.isMember(hr, USERNAME)).thenReturn(true);

    assertEquals(List.of(new SearchFieldSpace("48", "legal", "Legal"), new SearchFieldSpace("12", "hr", "HR")),
                 SearchFieldSpace.getMemberSpaces(List.of(48l, 30l, 999l, 12l), spaceService, USERNAME));
  }

  @Test
  public void shouldGiveNoSpaceToAVisitor() {
    mockSpace(12, "hr", "HR");
    when(spaceService.isMember(any(Space.class), any())).thenReturn(true);

    assertEquals(List.of(), SearchFieldSpace.getMemberSpaces(List.of(12l), spaceService, null));
  }

  @Test
  public void shouldGiveTheOtherSpacesThatStillExist() {
    Space legal = mockSpace(48, "legal", "Legal");
    mockSpace(30, "secret", "Secret project");
    when(spaceService.isMember(legal, USERNAME)).thenReturn(true);

    assertEquals(List.of(30L), SearchFieldSpace.getOtherSpaceIds(List.of(48L, 30L, 999L), spaceService, USERNAME));
    assertEquals(List.of(48L, 30L), SearchFieldSpace.getOtherSpaceIds(List.of(48L, 30L, 999L), spaceService, null));
  }

  private Space mockSpace(long id, String prettyName, String displayName) {
    Space space = mock(Space.class);
    when(space.getId()).thenReturn(String.valueOf(id));
    when(space.getPrettyName()).thenReturn(prettyName);
    when(space.getDisplayName()).thenReturn(displayName);
    when(spaceService.getSpaceById(id)).thenReturn(space);
    return space;
  }

}
