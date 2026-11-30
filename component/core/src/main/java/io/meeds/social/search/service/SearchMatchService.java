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
package io.meeds.social.search.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.spi.ComponentAdapter;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.plugin.SearchMatchPlugin;

/**
 * Collects the answers of the {@link SearchMatchPlugin} contributors of one
 * unified-search content type and merges them, once, for every host: a host
 * calls {@link #collect(String, SearchMatchRequest, List)} and writes the ids
 * it returns into its own query, beside its permission filters; it keeps no
 * merge logic of its own.
 *
 * @since 8.0
 */
@Service
public class SearchMatchService {

  /**
   * The grammar a contributed id must match to reach a host's query: letters,
   * digits and dashes, 64 characters at most. Any other id is dropped.
   */
  public static final String   CONTRIBUTED_ID_PATTERN = "[A-Za-z0-9-]{1,64}";

  /** The number of contributed ids a search keeps, all contributors merged. */
  public static final int      MAX_CONTRIBUTED        = 1000;

  private static final Pattern CONTRIBUTED_ID         = Pattern.compile(CONTRIBUTED_ID_PATTERN);

  private static final Log     LOG                    = ExoLogger.getLogger(SearchMatchService.class);

  /**
   * Asks every contributor of a content type once for the objects matching a
   * keyword, and merges their answers.
   * <p>
   * The contributors are looked up by type at each call, kept when their
   * {@link SearchMatchPlugin#getContentType()} is the given content type, and
   * called in the order of their implementation's fully qualified class name,
   * whatever the order the container registered them in (the Kernel-Spring
   * bridge keeps no Spring bean name in the container, it registers each bean
   * under its class); the given legacy contributors are called next, in the
   * order given. Each object id is kept once, at most
   * {@value #MAX_CONTRIBUTED} in all, with the match line of the first
   * contributor that gave it, or none when that contributor gave none (as the
   * task and file searches merged their contributors); an id outside
   * {@value #CONTRIBUTED_ID_PATTERN} is dropped. A contributor that throws is
   * logged and skipped.
   *
   * @param contentType the host's unified-search content type
   * @param request what the contributors are asked
   * @param legacyContributors the host's deprecated contributors, each wrapped
   *          as a {@link SearchMatchPlugin}, or an empty list
   * @return the merged answer, {@link SearchMatches#EMPTY} when no contributor
   *         found anything, never null
   */
  public SearchMatches collect(String contentType, SearchMatchRequest request, List<SearchMatchPlugin> legacyContributors) {
    if (StringUtils.isBlank(contentType) || request == null) {
      return SearchMatches.EMPTY;
    }
    List<SearchMatchPlugin> contributors = new ArrayList<>(getContributors(contentType));
    if (legacyContributors != null) {
      legacyContributors.stream().filter(Objects::nonNull).forEach(contributors::add);
    }
    if (contributors.isEmpty()) {
      return SearchMatches.EMPTY;
    }
    LinkedHashSet<String> ids = new LinkedHashSet<>();
    Map<String, SearchFieldMatches> matches = new HashMap<>();
    for (SearchMatchPlugin contributor : contributors) {
      if (ids.size() >= MAX_CONTRIBUTED) {
        break;
      }
      SearchMatches answer = search(contributor, request);
      if (answer != null && answer.ids() != null) {
        merge(contributor, answer, ids, matches);
      }
    }
    return ids.isEmpty() ? SearchMatches.EMPTY : new SearchMatches(List.copyOf(ids), matches);
  }

  /**
   * The contributors of a content type, looked up by type in the current
   * container (an add-on's Spring {@code @Service} is registered there by the
   * Kernel-Spring bridge, whatever its add-on's boot order) and sorted by
   * {@link #getContributorName(ComponentAdapter)}. A contributor that cannot be
   * instantiated, or whose content type cannot be read, is logged and left out.
   *
   * @param contentType the content type the contributors must declare
   * @return the contributors, sorted, empty when none
   */
  List<SearchMatchPlugin> getContributors(String contentType) {
    ExoContainer container = ExoContainerContext.getCurrentContainerIfPresent();
    if (container == null) {
      return List.of();
    }
    List<ComponentAdapter<SearchMatchPlugin>> adapters = container.getComponentAdaptersOfType(SearchMatchPlugin.class);
    if (adapters == null || adapters.isEmpty()) {
      return List.of();
    }
    return adapters.stream()
                   .filter(Objects::nonNull)
                   .sorted(Comparator.comparing(SearchMatchService::getContributorName))
                   .map(this::getContributorInstance)
                   .filter(Objects::nonNull)
                   .filter(contributor -> hasContentType(contributor, contentType))
                   .toList();
  }

  /**
   * The name a contributor is ordered by: the fully qualified name of its
   * adapter's implementation class, which the Kernel-Spring bridge sets to the
   * bean's class, or else its component key.
   *
   * @param adapter the contributor's adapter in the container
   * @return the name, never null
   */
  static String getContributorName(ComponentAdapter<?> adapter) {
    Class<?> implementation = adapter.getComponentImplementation();
    if (implementation != null) {
      return implementation.getName();
    }
    Object key = adapter.getComponentKey();
    return key instanceof Class<?> keyClass ? keyClass.getName() : String.valueOf(key);
  }

  /**
   * The contributor an adapter holds, or null when it cannot be instantiated.
   *
   * @param adapter the contributor's adapter in the container
   * @return the contributor, or null
   */
  private SearchMatchPlugin getContributorInstance(ComponentAdapter<SearchMatchPlugin> adapter) {
    try {
      Object instance = adapter.getComponentInstance();
      return instance instanceof SearchMatchPlugin contributor ? contributor : null;
    } catch (RuntimeException e) {
      LOG.warn("Search contributor {} could not be instantiated, the search goes on without it: {}",
               getContributorName(adapter),
               e.getMessage());
      return null;
    }
  }

  /**
   * Whether a contributor declares a content type; a contributor that throws
   * is logged and answers false.
   *
   * @param contributor the contributor
   * @param contentType the content type searched
   * @return true when the contributor contributes to that content type
   */
  private boolean hasContentType(SearchMatchPlugin contributor, String contentType) {
    try {
      return StringUtils.equals(contentType, contributor.getContentType());
    } catch (RuntimeException e) {
      LOG.warn("Search contributor {} gave no content type, the search goes on without it: {}",
               contributor.getClass().getName(),
               e.getMessage());
      return false;
    }
  }

  /**
   * Asks one contributor; a contributor that throws is logged and answers
   * null.
   *
   * @param contributor the contributor
   * @param request what it is asked
   * @return its answer, or null
   */
  private SearchMatches search(SearchMatchPlugin contributor, SearchMatchRequest request) {
    try {
      return contributor.search(request);
    } catch (RuntimeException e) {
      LOG.warn("Search contributor {} failed, the search goes on without it: {}",
               contributor.getClass().getName(),
               e.getMessage());
      return null;
    }
  }

  /**
   * Adds one contributor's answer to the merged one: each id once, in the
   * contributor's order, up to {@value #MAX_CONTRIBUTED} ids in all; an id
   * already kept keeps the line its first contributor gave, if any; an id
   * outside the grammar is dropped.
   *
   * @param contributor the contributor that answered, named in the log
   * @param answer its answer
   * @param ids the merged ids, in order
   * @param matches the merged match lines
   */
  private void merge(SearchMatchPlugin contributor,
                     SearchMatches answer,
                     LinkedHashSet<String> ids,
                     Map<String, SearchFieldMatches> matches) {
    for (String id : answer.ids()) {
      if (ids.size() >= MAX_CONTRIBUTED) {
        return;
      }
      if (id == null || !CONTRIBUTED_ID.matcher(id).matches()) {
        LOG.debug("Search contributor {} gave an id outside the contributed id grammar, dropped",
                  contributor.getClass().getName());
        continue;
      }
      if (!ids.add(id)) {
        continue;
      }
      SearchFieldMatches line = answer.matches() == null ? null : answer.matches().get(id);
      if (line != null) {
        matches.put(id, line);
      }
    }
  }

}
