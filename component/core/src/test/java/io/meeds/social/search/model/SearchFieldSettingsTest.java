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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

import io.meeds.social.util.JsonUtils;

public class SearchFieldSettingsTest {

  private static final Set<String> LANGUAGES     = Set.of("en", "fr");

  private static final Set<String> ENABLED_TYPES = IntStream.rangeClosed(1, 101)
                                                            .mapToObj(id -> "type" + id)
                                                            .collect(Collectors.toCollection(() -> new HashSet<>(Set.of("notes"))));

  @Test
  public void shouldSearchEverywhereWhenNoSettingIsStored() {
    SearchFieldSettings expected = new SearchFieldSettings(List.of(), List.of(), null, true, false);
    assertEquals(expected, SearchFieldSettings.parse(null));
    assertEquals(expected, SearchFieldSettings.parse(""));
    assertEquals(expected, SearchFieldSettings.parse("{}"));
  }

  @Test
  public void shouldKeepTheSettingsThroughStorage() {
    SearchFieldSettings settings = SearchFieldSettings.parse("""
        {
          "spaceIds": [48, 12],
          "contentTypes": ["notes", "news"],
          "placeholder": {"en": "Search HR resources", "fr": "Rechercher dans les ressources RH", "pt_BR": " "},
          "showFilterIcon": false,
          "allowHiding": true
        }
        """);
    assertEquals(List.of(48l, 12l), settings.getSpaceIds());
    assertEquals(List.of("notes", "news"), settings.getContentTypes());
    assertEquals(Map.of("en", "Search HR resources", "fr", "Rechercher dans les ressources RH"), settings.getPlaceholder());
    assertFalse(settings.getShowFilterIcon());
    assertTrue(settings.getAllowHiding());
    assertEquals(settings, SearchFieldSettings.parse(JsonUtils.toJsonString(settings)));
  }

  @Test
  public void shouldDropValuesThePortletCannotUse() {
    SearchFieldSettings settings = SearchFieldSettings.parse("""
        {
          "spaceIds": [5, 0, -3, null, 5],
          "contentTypes": ["notes", "<script>", "", null, "notes"],
          "placeholder": {"<b>": "Text", "en": "%s"}
        }
        """.formatted(StringUtils.repeat('a', 300)));
    assertEquals(List.of(5l), settings.getSpaceIds());
    assertEquals(List.of("notes"), settings.getContentTypes());
    assertEquals(Map.of("en", StringUtils.repeat('a', 255)), settings.getPlaceholder());
  }

  @Test
  public void shouldRefuseToSaveMoreFiltersThanTheLimit() {
    List<Long> spaceIds = IntStream.rangeClosed(1, 101).mapToObj(Long::valueOf).toList();
    List<String> contentTypes = spaceIds.stream().map(id -> "type" + id).toList();
    String atTheLimit = toJson(spaceIds.subList(0, 100), contentTypes.subList(0, 100));
    assertEquals(SearchFieldSettings.parse(atTheLimit), submit(atTheLimit));

    String tooManySpaces = toJson(spaceIds, List.of());
    assertThrows(IllegalArgumentException.class, () -> submit(tooManySpaces));
    String tooManyTypes = toJson(List.of(), contentTypes);
    assertThrows(IllegalArgumentException.class, () -> submit(tooManyTypes));
  }

  @Test
  public void shouldKeepFilteringWhenMoreFiltersThanTheLimitAreStored() {
    List<Long> spaceIds = IntStream.rangeClosed(1, 101).mapToObj(Long::valueOf).toList();
    List<String> contentTypes = spaceIds.stream().map(id -> "type" + id).toList();
    SearchFieldSettings settings = SearchFieldSettings.parse(toJson(spaceIds, contentTypes));
    assertEquals(spaceIds.subList(0, 100), settings.getSpaceIds());
    assertEquals(contentTypes.subList(0, 100), settings.getContentTypes());
  }

  @Test
  public void shouldFollowTheFiltersWhenTheCustomPlaceholderIsEmpty() {
    assertNull(SearchFieldSettings.parse("{\"placeholder\": {\"en\": \" \"}}").getPlaceholder());
  }

  /** The editor never saw the spaces they are not a member of: they stay selected, in their place */
  @Test
  public void shouldKeepTheStoredSpacesTheEditorCannotSee() {
    SearchFieldSettings settings = submit("{\"spaceIds\": [3, 2]}");
    settings.keepOtherSpaces(List.of(1L, 2L, 4L), List.of(1L), List.of(2L, 4L));
    assertEquals(List.of(3L, 2L, 4L), settings.getSpaceIds());

    SearchFieldSettings unchanged = submit("{\"spaceIds\": [2]}");
    unchanged.keepOtherSpaces(List.of(1L, 2L), List.of(2L), List.of(1L));
    assertEquals(List.of(1L, 2L), unchanged.getSpaceIds());

    SearchFieldSettings deleted = submit("{\"spaceIds\": [2]}");
    deleted.keepOtherSpaces(List.of(1L, 9L, 2L), List.of(2L), List.of(1L));
    assertEquals("A space deleted since is dropped", List.of(1L, 2L), deleted.getSpaceIds());

    SearchFieldSettings full = submit("{\"spaceIds\": ["
        + IntStream.rangeClosed(1, 100).mapToObj(String::valueOf).collect(Collectors.joining(",")) + "]}");
    List<Long> stored = List.of(101L);
    List<Long> member = List.of();
    assertThrows(IllegalArgumentException.class, () -> full.keepOtherSpaces(stored, member, stored));
  }

  @Test
  public void shouldRefuseUnreadableSettings() {
    assertThrows(IllegalArgumentException.class, () -> SearchFieldSettings.parse("{not json"));
    assertThrows(IllegalArgumentException.class, () -> SearchFieldSettings.parse("{\"spaceIds\": [\"hr\"]}"));
  }

  @Test
  public void shouldAcceptOnlyTheContentTypesTheEditorCanSearchOrAlreadyStored() {
    SearchFieldSettings stored = SearchFieldSettings.parse("{\"contentTypes\": [\"former\"]}");
    SearchFieldSettings settings = SearchFieldSettings.parse("{\"contentTypes\": [\"notes\", \"former\"]}");
    settings.check(stored, ENABLED_TYPES, LANGUAGES, "en");

    SearchFieldSettings unknown = SearchFieldSettings.parse("{\"contentTypes\": [\"disabled\"]}");
    assertEquals(SearchFieldSettings.CONTENT_TYPES,
                 assertThrows(IllegalArgumentException.class, () -> unknown.check(stored, ENABLED_TYPES, LANGUAGES, "en")).getMessage());
  }

  @Test
  public void shouldRefuseAChangedPlaceholderTooLongInAnotherLanguageOrWithoutTheDefaultOne() {
    SearchFieldSettings stored = SearchFieldSettings.parse("{\"placeholder\": {\"de\": \"Suchen\"}}");
    assertPlaceholderRefused(stored, Map.of("en", StringUtils.repeat('a', 256)));
    assertPlaceholderRefused(stored, Map.of("en", "Find", "xx", "Find"));
    assertPlaceholderRefused(stored, Map.of("fr", "Chercher"));

    // A language the platform lost is kept, and the stored text sent back as it is
    new SearchFieldSettings(List.of(), List.of(), Map.of("en", "Find", "de", "Finden"), true, false).check(stored,
                                                                                                         ENABLED_TYPES,
                                                                                                         LANGUAGES,
                                                                                                         "en");
    new SearchFieldSettings(List.of(), List.of(), Map.of("de", "Suchen"), true, false).check(stored, ENABLED_TYPES, LANGUAGES, "en");
    new SearchFieldSettings(List.of(), List.of(), Map.of(), true, false).check(stored, ENABLED_TYPES, LANGUAGES, "en");
  }

  @Test
  public void shouldRefuseInTheDrawerWhatTheChecksRefuse() {
    SearchFieldSettings stored = SearchFieldSettings.parse(null);
    assertEquals(SearchFieldSettings.PLACEHOLDER_FIELD,
                 assertThrows(IllegalArgumentException.class,
                              () -> submit("{\"placeholder\": {\"en\": \"%s\"}}".formatted(StringUtils.repeat('a', 256)))).getMessage());
    assertEquals(SearchFieldSettings.CONTENT_TYPES,
                 assertThrows(IllegalArgumentException.class,
                              () -> SearchFieldSettings.parseSubmitted("{\"contentTypes\": [\"disabled\"]}",
                                                                       stored,
                                                                       ENABLED_TYPES,
                                                                       LANGUAGES,
                                                                       "en")).getMessage());
  }

  private void assertPlaceholderRefused(SearchFieldSettings stored, Map<String, String> placeholder) {
    SearchFieldSettings settings = new SearchFieldSettings(List.of(), List.of(), placeholder, true, false);
    assertEquals(SearchFieldSettings.PLACEHOLDER_FIELD,
                 assertThrows(IllegalArgumentException.class,
                              () -> settings.check(stored, ENABLED_TYPES, LANGUAGES, "en")).getMessage());
  }

  private static SearchFieldSettings submit(String json) {
    return SearchFieldSettings.parseSubmitted(json, SearchFieldSettings.parse(null), ENABLED_TYPES, LANGUAGES, "en");
  }

  private String toJson(List<Long> spaceIds, List<String> contentTypes) {
    return JsonUtils.toJsonString(new SearchFieldSettings(spaceIds, contentTypes, null, true, false));
  }

}
