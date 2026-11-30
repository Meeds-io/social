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
package io.meeds.social.search.model;

import java.util.List;
import java.util.Map;

/**
 * What a search contributor answers, and what
 * {@code io.meeds.social.search.service.SearchMatchService#collect} returns to
 * the host once every contributor's answer is merged.
 *
 * @param ids the matching object ids, as the host's search index knows them,
 *          best first
 * @param matches what matched, per object id; an object may have none
 * @since 8.0
 */
public record SearchMatches(List<String> ids, Map<String, SearchFieldMatches> matches) {

  /** The answer of a contributor that found nothing or could not search. */
  public static final SearchMatches EMPTY = new SearchMatches(List.of(), Map.of());

}
