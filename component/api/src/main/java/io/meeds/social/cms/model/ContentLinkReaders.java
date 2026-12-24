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
package io.meeds.social.cms.model;

import java.util.List;

/**
 * Who may open a linked content, told for no reader in particular. It may be
 * narrower than the content's own view check, never wider.
 *
 * @param allUsers whether every signed-in user may open it
 * @param groups   the groups, a space's included, whose members may open it
 * @param title    the title to show them, plain text
 * @param address  where it opens with no sign-in, a path of the platform; null
 *                   when it does not
 */
public record ContentLinkReaders(boolean allUsers, List<String> groups, String title, String address) {

  /** No reader is known: nothing is told of the content */
  public static final ContentLinkReaders UNKNOWN = new ContentLinkReaders(false, null, null, null);

  public ContentLinkReaders {
    groups = groups == null ? List.of() : List.copyOf(groups);
  }

  public static ContentLinkReaders ofGroup(String groupId, String title) {
    return new ContentLinkReaders(false, List.of(groupId), title, null);
  }

}
