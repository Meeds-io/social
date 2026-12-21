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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.apache.commons.lang3.StringUtils;

import io.meeds.social.util.JsonUtils;
import io.meeds.social.util.SettingsTranslationUtils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Settings of a Search field window, stored as JSON in its preferences
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchFieldSettings {

  public static final int     MAX_FILTER_VALUES      = 100;

  public static final int     MAX_PLACEHOLDER_LENGTH = 255;

  public static final String  CONTENT_TYPES          = "contentTypes";

  public static final String  PLACEHOLDER_FIELD      = "placeholder";

  private static final String CONTENT_TYPE_PATTERN   = "[\\w.-]{1,100}";

  private static final String LANGUAGE_PATTERN       = "[A-Za-z]{2,3}(?:[-_][A-Za-z0-9]{2,8})*+";

  /** Spaces to search in, empty for all */
  private List<Long>          spaceIds;

  /** Names of the search connectors to search with, empty for all */
  private List<String>        contentTypes;

  /** Custom placeholder by language, null for the one that follows the filters */
  private Map<String, String> placeholder;

  private Boolean             showFilterIcon;

  /** Whether each user can hide the search for themselves */
  private Boolean             allowHiding;

  /**
   * @param json settings as stored, blank for the default ones
   * @return complete settings, holding only values the portlet can use
   * @throws IllegalArgumentException when the settings can't be read
   */
  public static SearchFieldSettings parse(String json) {
    SearchFieldSettings settings = read(json);
    settings.spaceIds = limit(settings.spaceIds);
    settings.contentTypes = limit(settings.contentTypes);
    return settings;
  }

  /**
   * @param json settings as posted by an editor
   * @param stored the stored settings
   * @param enabledContentTypes the content types the editor can search
   * @param platformLanguages the platform's language tags
   * @param defaultLanguage the platform's default language tag
   * @return complete settings, holding only values the portlet can use
   * @throws IllegalArgumentException when the settings can't be read, hold
   *           more than {@link #MAX_FILTER_VALUES} spaces or content types,
   *           or a value {@link #check} refuses
   */
  public static SearchFieldSettings parseSubmitted(String json,
                                                   SearchFieldSettings stored,
                                                   Collection<String> enabledContentTypes,
                                                   Collection<String> platformLanguages,
                                                   String defaultLanguage) {
    SearchFieldSettings settings = read(json);
    if (settings.spaceIds.size() > MAX_FILTER_VALUES || settings.contentTypes.size() > MAX_FILTER_VALUES) {
      throw new IllegalArgumentException("searchField.settings.tooManyFilters");
    }
    SearchFieldSettings submitted = JsonUtils.fromJsonString(json, SearchFieldSettings.class);
    (submitted == null ? settings : submitted).check(stored, enabledContentTypes, platformLanguages, defaultLanguage);
    return settings;
  }

  /**
   * The rules every writer applies, the drawer and the layout tools: a content
   * type the editor can search or already stored, and a placeholder in the
   * platform's or the stored languages, holding the default one once changed.
   *
   * @param stored the stored settings
   * @param enabledContentTypes the content types the editor can search
   * @param platformLanguages the platform's language tags
   * @param defaultLanguage the platform's default language tag
   * @throws IllegalArgumentException naming the refused setting,
   *           {@link #CONTENT_TYPES} or {@link #PLACEHOLDER_FIELD}
   */
  public void check(SearchFieldSettings stored,
                    Collection<String> enabledContentTypes,
                    Collection<String> platformLanguages,
                    String defaultLanguage) {
    List<String> types = contentTypes == null ? List.of() : contentTypes;
    List<String> storedTypes = stored.getContentTypes() == null ? List.of() : stored.getContentTypes();
    if (types.size() > MAX_FILTER_VALUES
        || types.stream().anyMatch(type -> !enabledContentTypes.contains(type) && !storedTypes.contains(type))) {
      throw new IllegalArgumentException(CONTENT_TYPES);
    }
    Map<String, String> written = normalizePlaceholder(placeholder);
    if (!Objects.equals(written, stored.getPlaceholder())
        && (!SettingsTranslationUtils.isValid(placeholder, stored.getPlaceholder(), MAX_PLACEHOLDER_LENGTH, platformLanguages)
            || written != null && !written.containsKey(defaultLanguage))) {
      throw new IllegalArgumentException(PLACEHOLDER_FIELD);
    }
  }

  /**
   * An editor is shown only the selected spaces they are a member of: the other
   * stored ones stay selected, in their place, the chosen ones filling the
   * places of the editor's spaces. A stored space in neither list, deleted
   * since, is dropped.
   *
   * @param storedSpaceIds spaces selected before the change
   * @param memberSpaceIds those of them the editor is a member of
   * @param otherSpaceIds those of them that exist and the editor is not a
   *          member of
   * @throws IllegalArgumentException when the spaces would be more than
   *           {@link #MAX_FILTER_VALUES}
   */
  public void keepOtherSpaces(List<Long> storedSpaceIds, Collection<Long> memberSpaceIds, Collection<Long> otherSpaceIds) {
    Iterator<Long> chosen = spaceIds.iterator();
    List<Long> kept = new ArrayList<>();
    for (Long id : storedSpaceIds) {
      Long keptId = null;
      if (memberSpaceIds.contains(id)) {
        keptId = nextNotIn(chosen, kept);
      } else if (otherSpaceIds.contains(id)) {
        keptId = id;
      }
      if (keptId != null && !kept.contains(keptId)) {
        kept.add(keptId);
      }
    }
    chosen.forEachRemaining(id -> {
      if (!kept.contains(id)) {
        kept.add(id);
      }
    });
    if (kept.size() > MAX_FILTER_VALUES) {
      throw new IllegalArgumentException("searchField.settings.tooManyFilters");
    }
    spaceIds = kept;
  }

  private static Long nextNotIn(Iterator<Long> ids, List<Long> excluded) {
    while (ids.hasNext()) {
      Long id = ids.next();
      if (!excluded.contains(id)) {
        return id;
      }
    }
    return null;
  }

  private static SearchFieldSettings read(String json) {
    SearchFieldSettings settings;
    try {
      settings = JsonUtils.fromJsonString(json, SearchFieldSettings.class);
    } catch (Exception e) {
      throw new IllegalArgumentException("searchField.settings.invalid", e);
    }
    if (settings == null) {
      settings = new SearchFieldSettings();
    }
    return new SearchFieldSettings(normalizeSpaceIds(settings.spaceIds),
                                   normalizeContentTypes(settings.contentTypes),
                                   normalizePlaceholder(settings.placeholder),
                                   !Boolean.FALSE.equals(settings.showFilterIcon),
                                   Boolean.TRUE.equals(settings.allowHiding));
  }

  private static <T> List<T> limit(List<T> values) {
    return values.stream().limit(MAX_FILTER_VALUES).toList();
  }

  private static List<Long> normalizeSpaceIds(List<Long> spaceIds) {
    return spaceIds == null ? List.of() :
                            spaceIds.stream()
                                    .filter(id -> id != null && id > 0)
                                    .distinct()
                                    .toList();
  }

  private static List<String> normalizeContentTypes(List<String> contentTypes) {
    return contentTypes == null ? List.of() :
                                contentTypes.stream()
                                            .filter(Objects::nonNull)
                                            .filter(type -> type.matches(CONTENT_TYPE_PATTERN))
                                            .distinct()
                                            .toList();
  }

  private static Map<String, String> normalizePlaceholder(Map<String, String> placeholder) {
    Map<String, String> result = new TreeMap<>();
    if (placeholder != null) {
      placeholder.forEach((language, label) -> {
        if (language.matches(LANGUAGE_PATTERN) && StringUtils.isNotBlank(label)) {
          result.put(language, StringUtils.left(label, MAX_PLACEHOLDER_LENGTH));
        }
      });
    }
    return result.isEmpty() ? null : result;
  }

}
