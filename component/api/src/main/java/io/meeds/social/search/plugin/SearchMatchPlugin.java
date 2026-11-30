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
package io.meeds.social.search.plugin;

import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;

/**
 * A contribution to the keyword search of one unified-search content type:
 * an add-on that holds searchable data about objects of another add-on (for
 * instance values typed in a form attached to a note, an article or a space)
 * names the objects matching the keyword, and what matched, so that they
 * appear among that content type's results.
 * <p>
 * The host adds the contributed ids to its own query, inside the clause that
 * holds the viewer's permissions and every other filter: a contributed object
 * the viewer may not see by the host's own rule is never returned. The matched
 * fields are attached only to the objects the host returns. The host reaches
 * the contributors through
 * {@code io.meeds.social.search.service.SearchMatchService#collect}, which
 * merges them, and never calls a contributor itself.
 * <p>
 * A contributor is a Spring {@code @Service} with an explicit, unique bean
 * name, non-final, looked up by type when a search runs; it carries no
 * business logic and delegates to its add-on's service layer.
 *
 * @since 8.0
 */
public interface SearchMatchPlugin {

  /**
   * The unified-search content type this contributor adds results to: the
   * {@code contentType} of the host's search connector, for instance
   * {@code notes}, {@code news}, {@code space}, {@code task} or
   * {@code document}.
   *
   * @return the content type, never null
   */
  String getContentType();

  /**
   * Finds the objects matching a keyword in the contributor's own data, for one
   * viewer. Called once per keyword search, on the request thread: the
   * contributor bounds its backend request by a deadline and its preparation by
   * size, and answers an empty result, never an exception, when its backend is
   * unavailable. The host adds no timeout of its own.
   *
   * @param request the viewer, the keyword, the spaces the search is restricted
   *          to, the number of results wanted and the viewer's locale
   * @return the matching object ids, best first, and what matched for each,
   *         never null
   */
  SearchMatches search(SearchMatchRequest request);

}
