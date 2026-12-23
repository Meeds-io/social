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
package io.meeds.social.portlet.model;

import java.util.List;

import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.search.model.SearchFieldSpace;

/**
 * The stored settings of a Search field window, with the name of its setting,
 * which a save can change, and the selected spaces the user can see
 *
 * @param limitedToSpaces whether the search is limited to some spaces, which
 *          the user may be a member of none of
 * @param otherSpaces number of existing selected spaces the editor isn't a member of, 0
 *          for any other user
 */
public record SearchFieldStoredSettings(String name,
                                        SearchFieldSettings settings,
                                        List<SearchFieldSpace> spaces,
                                        boolean limitedToSpaces,
                                        int otherSpaces) {
}
