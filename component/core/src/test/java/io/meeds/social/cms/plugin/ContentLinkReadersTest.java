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
package io.meeds.social.cms.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.core.activity.model.ActivityStreamImpl;
import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.activity.plugin.ActivityContentLinkPlugin;
import io.meeds.social.cms.model.ContentLinkReaders;
import io.meeds.social.html.model.HtmlTransformerContext;
import io.meeds.social.html.utils.HtmlUtils;
import io.meeds.social.space.plugin.SpaceContentLinkPlugin;

/** Who the space and the activity types answer may open their contents */
@ExtendWith(MockitoExtension.class)
class ContentLinkReadersTest {

  @Mock
  private SpaceService              spaceService;

  @Mock
  private ActivityManager           activityManager;

  @InjectMocks
  private SpaceContentLinkPlugin    spacePlugin;

  @InjectMocks
  private ActivityContentLinkPlugin activityPlugin;

  @Test
  void testASpaceIsItsMembers() {
    when(spaceService.getSpaceById("5")).thenReturn(space());

    assertEquals(new ContentLinkReaders(false, List.of("/spaces/sales"), "Sales", null), spacePlugin.getReaders("5", Locale.ENGLISH));
    assertEquals(ContentLinkReaders.UNKNOWN, spacePlugin.getReaders("6", Locale.ENGLISH));
  }

  @Test
  void testAPostOfASpaceIsItsMembersWithATitleMadeForNoReader() {
    ExoSocialActivityImpl activity = activity(ActivityStream.Type.SPACE);
    when(activityManager.getActivityTitle(activity)).thenReturn("<p>raw</p>");
    when(spaceService.getSpaceByPrettyName("sales")).thenReturn(space());
    try (MockedStatic<HtmlUtils> html = Mockito.mockStatic(HtmlUtils.class)) {
      html.when(() -> HtmlUtils.transform(Mockito.eq("<p>raw</p>"), any())).thenAnswer(call -> {
        HtmlTransformerContext context = call.getArgument(1);
        assertTrue(context.isSystem());
        assertEquals(Locale.FRENCH, context.getLocale());
        return "<p>Hello <b>" + "x".repeat(60) + "</b></p>";
      });

      ContentLinkReaders readers = activityPlugin.getReaders("1", Locale.FRENCH);

      assertEquals(List.of("/spaces/sales"), readers.groups());
      assertTrue(readers.title().startsWith("Hello xxx") && readers.title().length() == 50, readers.title());
      assertFalse(readers.allUsers());
    }
  }

  @Test
  void testACommentAPersonalPostAndOneItsTypeDecidesAreUnknown() {
    activity(ActivityStream.Type.USER);
    assertEquals(ContentLinkReaders.UNKNOWN, activityPlugin.getReaders("1", Locale.FRENCH));

    ExoSocialActivityImpl decided = activity(ActivityStream.Type.SPACE);
    when(activityManager.isActivityViewDecidedByType(decided)).thenReturn(true);
    assertEquals(ContentLinkReaders.UNKNOWN, activityPlugin.getReaders("1", Locale.FRENCH));

    activity(ActivityStream.Type.SPACE).isComment(true);
    assertEquals(ContentLinkReaders.UNKNOWN, activityPlugin.getReaders("1", Locale.FRENCH));
    assertEquals(ContentLinkReaders.UNKNOWN, activityPlugin.getReaders("404", Locale.FRENCH));
  }

  private ExoSocialActivityImpl activity(ActivityStream.Type type) {
    ExoSocialActivityImpl activity = new ExoSocialActivityImpl();
    ActivityStreamImpl stream = new ActivityStreamImpl();
    stream.setType(type);
    stream.setPrettyId("sales");
    activity.setActivityStream(stream);
    when(activityManager.getActivity("1")).thenReturn(activity);
    return activity;
  }

  private Space space() {
    Space space = new Space();
    space.setDisplayName("Sales");
    space.setGroupId("/spaces/sales");
    return space;
  }

}
