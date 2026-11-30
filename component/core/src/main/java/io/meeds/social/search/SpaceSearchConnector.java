/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.social.search;

import static org.exoplatform.social.core.jpa.search.SpaceIndexingServiceConnector.TEMPLATE_MANAGER_PATTERN;
import static org.exoplatform.social.core.jpa.search.SpaceIndexingServiceConnector.TEMPLATE_MANAGER_PREFIX;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import org.exoplatform.commons.search.es.ElasticSearchException;
import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.commons.utils.IOUtil;
import org.exoplatform.commons.utils.PropertyManager;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.storage.impl.StorageUtils;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.tag.TagService;

import io.meeds.social.search.model.SpaceSearchFilter;
import io.meeds.social.search.model.SpaceSearchResult;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.constant.SpaceRegistration;
import io.meeds.social.space.constant.SpaceVisibility;

import lombok.Getter;

public class SpaceSearchConnector {

  private static final String          PREFIX_COMMA_TO_APPEND        = ",%n%s";

  public static final String           PERMISSION_FIELD_REDACTOR     = "redactor";

  public static final String           PERMISSION_FIELD_PUBLISHER    = "publisher";

  public static final String           PERMISSION_FIELD_INVITED      = "invited";

  public static final String           PERMISSION_FIELD_PENDING      = "pending";

  public static final String           PERMISSION_FIELD_MANAGER      = "manager";

  public static final String           PERMISSION_FIELD_MEMBER       = "member";

  public static final String           SEARCH_QUERY_FILE_PATH_PARAM  = "query.file.path";

  public static final String           SEARCH_COUNT_FILE_PATH_PARAM  = "count.file.path";

  /** The property of {@code constructor.params} holding the contributed ids' boost. */
  public static final String           CONTRIBUTED_BOOST_PROPERTY    = "contributedBoost";

  /** The contributed ids' boost when none is configured or the value is invalid. */
  public static final double           DEFAULT_CONTRIBUTED_BOOST     = 1.0d;

  /** The smallest boost accepted for contributed ids. */
  public static final double           MIN_CONTRIBUTED_BOOST         = 0.1d;

  /** The largest boost accepted for contributed ids. */
  public static final double           MAX_CONTRIBUTED_BOOST         = 10d;

  private static final Log             LOG                           = ExoLogger.getLogger(SpaceSearchConnector.class);

  /**
   * The clause of the spaces a search contributor found by their form values,
   * appended to the term clause's {@code should}: it sits under {@code must},
   * in the {@code bool} whose {@code filter} holds the permissions, so a
   * contributed space is returned and counted only when the spaces listing
   * shows it to the viewer: a hidden space only to its members, the managers
   * of its template and super managers; a listed space to anyone.
   */
  private static final String          CONTRIBUTED_IDS_QUERY         = """
      ,
            {
              "ids":{
                "values": [@contributed_ids@],
                "boost": @contributed_boost@
              }
            }""";

  private static final String          CONTRIBUTED_IDS_QUERY_NAME    = "contributed_ids_query";

  /**
   * Term query of the searched text, analyzed by each field's own analyzer so
   * that the tokens searched are the ones the index holds: every token is
   * required and the last one, the one being typed, is a prefix
   * ({@code bool_prefix}); one edit is allowed on a token of two letters or
   * more when the text is one word ({@link #SINGLE_WORD_FUZZINESS}), of five
   * letters or more otherwise ({@link #MULTI_WORD_FUZZINESS}); the whole text
   * as a phrase, with one position of slop, is boosted. A text with no token
   * matches nothing. The text is written in a JSON string only, so no
   * character of it is query syntax.
   */
  private static final String          SEARCH_QUERY_TERM             = """
      "must":{
        "bool":{
          "should":[
            {
              "multi_match":{
                "query": "@term@",
                "fields": ["displayName", "description"],
                "type": "bool_prefix",
                "operator": "and"
              }
            },
            {
              "multi_match":{
                "query": "@term@",
                "fields": ["displayName", "description"],
                "type": "best_fields",
                "operator": "and",
                "fuzziness": "@fuzziness@"
              }
            },
            {
              "multi_match":{
                "query": "@term@",
                "fields": ["displayName", "description"],
                "type": "phrase",
                "slop": 1,
                "boost": 5
              }
            }@contributed_ids_query@
          ],
          "minimum_should_match": 1
        }
      },
      """;

  public static final String           PERMISSIONS_QUERY             = """
      {
        "terms":{
          "@permissions_field@": @permissions@
        }
      }
      """;

  public static final String           TEMPLATE_IDS_QUERY            = """
      {
        "terms":{
          "templateId": [@templateIds@]
        }
      }
      """;

  public static final String           CATEGORY_INCLUDE_EXCLUDE_QUERY = """
      {
        "bool": {
          "must": [
            {
              "terms": {
                "categoryId": [@categoryIds@]
              }
            }
          ],
          "must_not": [
            {
              "terms": {
                "categoryId": [@excludedCategoryIds@]
              }
            }
          ]
        }
      }
      """;
  
  public static final String           CATEGORY_IDS_QUERY            = """
      {
        "terms":{
          "categoryId": [@categoryIds@]
        }
      }
      """; 
  
  public static final String           EXCLUDE_CATEGORY_IDS_QUERY     = """
      {
        "bool": {
          "must_not": [
            {
              "terms": {
                "categoryId": [@excludedCategoryIds@]
              }
            }
          ]
        }
      }
      """;

  public static final String           VISIBILITY_QUERY              = """
      {
        "terms":{
          "visibility": ["@visibility@"]
        }
      }
      """;

  public static final String           REGISTRATION_QUERY            = """
      {
        "terms":{
          "registration": ["@registration@"]
        }
      }
      """;

  public static final String           DEFAULT_SORTING_QUERY         = """
          {
            "_score": {
              "order": "desc"
            }
          }
      """;

  public static final String           SORTING_QUERY                  = """
          {
            "@sortField@": {
              "order": "@sortOrder@"
            }
          },
          "_score"
      """;

  /**
   * One edit allowed on each token of a one-word text, from two letters: a
   * single letter is matched exactly (and as a prefix when it ends the text)
   */
  public static final String           SINGLE_WORD_FUZZINESS         = "AUTO:2,1000";

  /** One edit allowed on the tokens of five letters or more of a longer text */
  public static final String           MULTI_WORD_FUZZINESS          = "AUTO:5,1000";

  private static final String          TERM_NAME                     = "term";

  private static final String          FUZZINESS_NAME                = "fuzziness";

  private static final String          PERMISSIONS_REPLACEMENT       = "@permissions@";

  private static final String          PERMISSIONS_FIELD_REPLACEMENT = "@permissions_field@";

  private final ConfigurationManager   configurationManager;

  private final ElasticSearchingClient client;

  private String                       index;

  private String                       searchQueryFilePath;

  private String                       countQueryFilePath;

  private String                       searchQuery;

  private String                       countQuery;

  @Getter
  private boolean                      enabled;

  /** The boost of the spaces found by their form values. */
  @Getter
  private double                       contributedBoost;

  /**
   * Reads the index, the search and count query templates, whether the
   * connector is enabled and the contributed ids' boost from the connector's
   * init params.
   *
   * @param configurationManager reads the query templates
   * @param client the search index client
   * @param initParams {@code constructor.params} ({@code index},
   *          {@code enabled}, {@value #CONTRIBUTED_BOOST_PROPERTY}) and the
   *          two template paths
   */
  public SpaceSearchConnector(ConfigurationManager configurationManager,
                              ElasticSearchingClient client,
                              InitParams initParams) {
    this.configurationManager = configurationManager;
    this.client = client;

    PropertiesParam param = initParams.getPropertiesParam("constructor.params");
    this.index = param.getProperty("index");

    this.searchQueryFilePath = initParams.getValueParam(SEARCH_QUERY_FILE_PATH_PARAM).getValue();
    this.searchQuery = retrieveQueryFromFile(searchQueryFilePath);

    this.countQueryFilePath = initParams.getValueParam(SEARCH_COUNT_FILE_PATH_PARAM).getValue();
    this.countQuery = retrieveQueryFromFile(countQueryFilePath);

    String enabledParam = param.getProperty("enabled");
    this.enabled = enabledParam == null || StringUtils.equals(enabledParam, "true");
    this.contributedBoost = parseContributedBoost(param.getProperty(CONTRIBUTED_BOOST_PROPERTY));
  }

  /**
   * Reads the contributed spaces' boost: a number from
   * {@link #MIN_CONTRIBUTED_BOOST} to {@link #MAX_CONTRIBUTED_BOOST}; an unset
   * value gives the default, and an invalid one the default and a warning.
   *
   * @param value the property's value
   * @return the boost
   */
  static double parseContributedBoost(String value) {
    if (StringUtils.isBlank(value)) {
      return DEFAULT_CONTRIBUTED_BOOST;
    }
    try {
      double boost = Double.parseDouble(value.trim());
      if (boost >= MIN_CONTRIBUTED_BOOST && boost <= MAX_CONTRIBUTED_BOOST) {
        return boost;
      }
    } catch (NumberFormatException e) {
      // falls through to the warning
    }
    LOG.warn("Property exo.search.space.contributed.boost '{}' is not a number from {} to {}, the default {} is used",
             value,
             MIN_CONTRIBUTED_BOOST,
             MAX_CONTRIBUTED_BOOST,
             DEFAULT_CONTRIBUTED_BOOST);
    return DEFAULT_CONTRIBUTED_BOOST;
  }

  public List<SpaceSearchResult> search(SpaceSearchFilter filter,
                                        long offset,
                                        long limit) {
    if (offset < 0) {
      throw new IllegalArgumentException("Offset must be positive");
    }
    if (limit < 0) {
      throw new IllegalArgumentException("Limit must be positive");
    }
    if (filter == null) {
      throw new IllegalArgumentException("Filter is mandatory");
    }
    if (StringUtils.isBlank(filter.getTerm())
        && !filter.isFavorites()
        && CollectionUtils.isEmpty(filter.getTagNames())) {
      throw new IllegalArgumentException("Filter term is mandatory");
    }

    Map<String, List<String>> metadataFilters = buildMetadatasFilter(filter);
    String esQuery = buildQueryStatement(filter, metadataFilters, retrieveSearchQuery(), offset, limit);
    String jsonResponse = this.client.sendRequest(esQuery, this.index);
    return buildResult(jsonResponse);
  }

  public int count(SpaceSearchFilter filter) {
    if (filter == null) {
      throw new IllegalArgumentException("Filter is mandatory");
    }
    if (StringUtils.isBlank(filter.getTerm())
        && !filter.isFavorites()
        && CollectionUtils.isEmpty(filter.getTagNames())) {
      throw new IllegalArgumentException("Filter term is mandatory");
    }

    Map<String, List<String>> metadataFilters = buildMetadatasFilter(filter);
    String esQuery = buildQueryStatement(filter, metadataFilters, retrieveCountQuery(), 0, 0);
    String jsonResponse = this.client.countRequest(esQuery, this.index);
    return buildCount(jsonResponse);
  }

  /**
   * Fills a query template in one pass: the term clause (with the contributed
   * ids, when any), the filters (categories, templates, favorites,
   * permissions, visibility, registration), the tags, the sort and the page.
   *
   * @param filter the search filter
   * @param metadataFilters the favorite and tag values, by metadata type
   * @param query the search or count template
   * @param offset the first result
   * @param limit the number of results
   * @return the query
   */
  private String buildQueryStatement(SpaceSearchFilter filter,
                                     Map<String, List<String>> metadataFilters,
                                     String query,
                                     long offset,
                                     long limit) {
    String termQuery = buildTermQueryStatement(filter.getTerm(), filter.getContributedIds());
    String favoriteQuery = buildFavoriteQueryStatement(metadataFilters.get(FavoriteService.METADATA_TYPE.getName()));
    String templateQuery = buildTemplateIdQueryStatement(filter);
    String categoryQuery = buildCategoryIdQueryStatement(filter);
    String permissionsQuery = buildPermissionsQuery(filter);
    String tagsQuery = buildTagsQueryStatement(metadataFilters.get(TagService.METADATA_TYPE.getName()));
    String visibilityQuery = buildVisibilityStatement(filter.getVisibility());
    String registrationQuery = buildRegistrationStatement(filter.getRegistration());
    String sortQuery = buildSortQuery(filter);
    boolean noCommaToTemplate = StringUtils.isBlank(categoryQuery) || StringUtils.isBlank(templateQuery);
    boolean noCommaToFavorite = StringUtils.isBlank(favoriteQuery) || StringUtils.isAllBlank(templateQuery, categoryQuery);
    boolean noCommaToPermission = StringUtils.isBlank(permissionsQuery)
                                  || StringUtils.isAllBlank(favoriteQuery, templateQuery, categoryQuery);
    boolean noCommaToVisibility = StringUtils.isBlank(visibilityQuery)
                                  || StringUtils.isAllBlank(permissionsQuery, favoriteQuery, templateQuery, categoryQuery);
    boolean noCommaToRegistration = StringUtils.isBlank(registrationQuery)
                                    || StringUtils.isAllBlank(visibilityQuery,
                                                              permissionsQuery,
                                                              favoriteQuery,
                                                              templateQuery,
                                                              categoryQuery);
    // one pass: a placeholder name typed in the term or a tag stays literal
    Map<String, String> values = new HashMap<>();
    values.put("term_query", termQuery);
    values.put("category_query", categoryQuery);
    values.put("template_query",
               noCommaToTemplate ? templateQuery : String.format(PREFIX_COMMA_TO_APPEND, templateQuery));
    values.put("favorite_query",
               noCommaToFavorite ? favoriteQuery : String.format(PREFIX_COMMA_TO_APPEND, favoriteQuery));
    values.put("permissions_query",
               noCommaToPermission ? permissionsQuery : String.format(PREFIX_COMMA_TO_APPEND, permissionsQuery));
    values.put("visibility_query",
               noCommaToVisibility ? visibilityQuery : String.format(PREFIX_COMMA_TO_APPEND, visibilityQuery));
    values.put("registration_query",
               noCommaToRegistration ? registrationQuery : String.format(PREFIX_COMMA_TO_APPEND, registrationQuery));
    values.put("tags_query", tagsQuery);
    values.put("sortQuery", sortQuery);
    values.put("offset", String.valueOf(offset));
    values.put("limit", String.valueOf(limit));
    return StorageUtils.fillQueryTemplate(query, values);
  }

  private String buildRegistrationStatement(SpaceRegistration registration) {
    if (registration == null) {
      return StringUtils.EMPTY;
    } else {
      return REGISTRATION_QUERY.replace("@registration@", StringUtils.lowerCase(registration.name()));
    }
  }

  private String buildVisibilityStatement(SpaceVisibility visibility) {
    if (visibility == null) {
      return StringUtils.EMPTY;
    } else {
      return VISIBILITY_QUERY.replace("@visibility@", StringUtils.lowerCase(visibility.name()));
    }
  }

  @SuppressWarnings({ "rawtypes", "unchecked" })
  private List<SpaceSearchResult> buildResult(String jsonResponse) {
    JSONParser parser = new JSONParser();

    Map json;
    try {
      json = (Map) parser.parse(jsonResponse);
    } catch (ParseException e) {
      throw new ElasticSearchException("Unable to parse JSON response", e);
    }

    JSONObject jsonResult = (JSONObject) json.get("hits");
    if (jsonResult == null) {
      return Collections.emptyList();
    }

    List<SpaceSearchResult> results = new ArrayList<>();
    JSONArray jsonHits = (JSONArray) jsonResult.get("hits");
    for (Object jsonHit : jsonHits) {
      try {
        SpaceSearchResult spaceSearchResult = new SpaceSearchResult();

        JSONObject jsonHitObject = (JSONObject) jsonHit;
        Long id = parseLong(jsonHitObject, "_id");
        spaceSearchResult.setId(id);

        JSONObject highlightSource = (JSONObject) jsonHitObject.get("highlight");
        if (highlightSource != null) {
          JSONArray nameExcepts = (JSONArray) highlightSource.get("displayName");
          if (nameExcepts != null) {
            String[] nameExceptsArray = (String[]) nameExcepts.toArray(new String[0]);
            spaceSearchResult.setNameExcerpts(Arrays.asList(nameExceptsArray));
          }
          JSONArray descriptionExcepts = (JSONArray) highlightSource.get("description");
          if (descriptionExcepts != null) {
            String[] descriptionExceptsArray = (String[]) descriptionExcepts.toArray(new String[0]);
            spaceSearchResult.setDescriptionExcerpts(Arrays.asList(descriptionExceptsArray));
          }
        }
        results.add(spaceSearchResult);
      } catch (Exception e) {
        LOG.warn("Error processing space search result item, ignore it from results", e);
      }
    }
    return results;
  }

  @SuppressWarnings({ "rawtypes", "unchecked" })
  private int buildCount(String jsonResponse) {
    JSONParser parser = new JSONParser();
    try {
      Map json = (Map) parser.parse(jsonResponse);
      String countString = json.getOrDefault("count", "0").toString();
      return Integer.parseInt(countString);
    } catch (ParseException e) {
      throw new ElasticSearchException("Unable to parse JSON response", e);
    }
  }

  private String retrieveSearchQuery() {
    if (StringUtils.isBlank(this.searchQuery) || PropertyManager.isDevelopping()) {
      this.searchQuery = retrieveQueryFromFile(searchQueryFilePath);
    }
    return this.searchQuery;
  }

  private String retrieveCountQuery() {
    if (StringUtils.isBlank(this.countQuery) || PropertyManager.isDevelopping()) {
      this.countQuery = retrieveQueryFromFile(countQueryFilePath);
    }
    return this.countQuery;
  }

  private String retrieveQueryFromFile(String filePath) {
    try {
      InputStream inputStream = this.configurationManager.getInputStream(filePath);
      return IOUtil.getStreamContentAsString(inputStream);
    } catch (Exception e) {
      throw new IllegalStateException("Error retrieving search query from file: " + filePath, e);
    }
  }

  private Map<String, List<String>> buildMetadatasFilter(SpaceSearchFilter filter) {
    Map<String, List<String>> metadataFilters = new HashMap<>();
    if (filter.isFavorites()) {
      metadataFilters.put(FavoriteService.METADATA_TYPE.getName(),
                          Collections.singletonList(String.valueOf(filter.getUserIdentityId())));
    }
    if (CollectionUtils.isNotEmpty(filter.getTagNames())) {
      metadataFilters.put(TagService.METADATA_TYPE.getName(), filter.getTagNames());
    }
    return metadataFilters;
  }

  private String buildFavoriteQueryStatement(List<String> values) {
    if (CollectionUtils.isEmpty(values)) {
      return "";
    }
    return new StringBuilder().append("{\"terms\":{")
                              .append("\"metadatas.favorites.metadataName.keyword\": [\"")
                              .append(StringUtils.join(values, "\",\""))
                              .append("\"]}}")
                              .toString();
  }

  private String buildTagsQueryStatement(List<String> values) {
    if (CollectionUtils.isEmpty(values)) {
      return "";
    }
    List<String> tagsQueryParts = values.stream()
                                        .map(value -> new StringBuilder().append("{\"term\": {\n")
                                                                         .append("            \"metadatas.tags.metadataName.keyword\": {\n")
                                                                         .append("              \"value\": \"")
                                                                         .append(StorageUtils.escapeJsonValue(value))
                                                                         .append("\",\n")
                                                                         .append("              \"case_insensitive\":true\n")
                                                                         .append("            }\n")
                                                                         .append("          }}")
                                                                         .toString())
                                        .toList();
    return new StringBuilder().append(",\"should\": [\n")
                              .append(StringUtils.join(tagsQueryParts, ","))
                              .append("      ],\n")
                              .append("      \"minimum_should_match\": 1")
                              .toString();
  }

  /**
   * The term clause: the searched text on the space's name and description,
   * or, when a search contributor found spaces by their form values, those
   * spaces' ids, at least one of them matching. With no contributed id, the
   * clause is the text's alone.
   *
   * @param phrase the searched text
   * @param contributedIds the contributed space ids, empty for none
   * @return the clause, empty when the text is blank
   */
  private String buildTermQueryStatement(String phrase, List<String> contributedIds) {
    if (StringUtils.isBlank(phrase)) {
      return "";
    }
    String text = StorageUtils.normalizeSearchText(phrase);
    String fuzziness = StringUtils.containsWhitespace(text) ? MULTI_WORD_FUZZINESS : SINGLE_WORD_FUZZINESS;
    // one pass: a placeholder name typed in the text stays literal
    return StorageUtils.fillQueryTemplate(SEARCH_QUERY_TERM,
                                          Map.of(TERM_NAME,
                                                 StorageUtils.escapeJsonValue(text),
                                                 FUZZINESS_NAME,
                                                 fuzziness,
                                                 CONTRIBUTED_IDS_QUERY_NAME,
                                                 buildContributedIdsQuery(contributedIds)));
  }

  /**
   * The contributed ids' clause, each id written as a JSON string through
   * {@link StorageUtils#escapeJsonValue(String)}, a second gate after the
   * search-match service's id grammar.
   *
   * @param contributedIds the contributed space ids
   * @return the clause, with its leading comma, or empty when there is none
   */
  private String buildContributedIdsQuery(List<String> contributedIds) {
    if (CollectionUtils.isEmpty(contributedIds)) {
      return "";
    }
    List<String> values = contributedIds.stream()
                                        .filter(StringUtils::isNotBlank)
                                        .map(id -> "\"" + StorageUtils.escapeJsonValue(id) + "\"")
                                        .toList();
    if (values.isEmpty()) {
      return "";
    }
    return StorageUtils.fillQueryTemplate(CONTRIBUTED_IDS_QUERY,
                                          Map.of("contributed_ids",
                                                 StringUtils.join(values, ","),
                                                 "contributed_boost",
                                                 String.valueOf(contributedBoost)));
  }

  private String buildPermissionsQuery(SpaceSearchFilter filter) {
    if (CollectionUtils.isNotEmpty(filter.getManagingTemplateIds()) && filter.getManagingTemplateIds().contains(0l)) {
      return StringUtils.EMPTY;
    }
    String permissionField = getPermissionField(filter);

    return PERMISSIONS_QUERY.replace(PERMISSIONS_FIELD_REPLACEMENT,
                                     permissionField == null ? "permissions" : permissionField)
                            .replace(PERMISSIONS_REPLACEMENT,
                                     getPermissionFieldValues(permissionField, filter));
  }

  private String getPermissionFieldValues(String permissionField, SpaceSearchFilter filter) {
    String username = filter.getUsername();
    if (CollectionUtils.isNotEmpty(filter.getManagingTemplateIds())
        && !username.startsWith(TEMPLATE_MANAGER_PREFIX)) {

      String managingTemplatePermissions = StringUtils.join(filter.getManagingTemplateIds()
                                                                  .stream()
                                                                  .map(id -> String.format(TEMPLATE_MANAGER_PATTERN, id))
                                                                  .toList(),
                                                            "\",\"");

      return permissionField == null ? String.format("[\"all\", \"%s\", \"%s\"]", username, managingTemplatePermissions) :
                                     String.format("[\"%s\", \"%s\"]", username, managingTemplatePermissions);
    } else {
      return permissionField == null ? String.format("[\"all\", \"%s\"]", username) :
                                     String.format("[\"%s\"]", username);
    }
  }

  private String buildTemplateIdQueryStatement(SpaceSearchFilter filter) {
    if (CollectionUtils.isNotEmpty(filter.getTemplateIds())) {
      return TEMPLATE_IDS_QUERY.replace("@templateIds@", StringUtils.join(filter.getTemplateIds(), ","));
    } else {
      return StringUtils.EMPTY;
    }
  }

  private String buildCategoryIdQueryStatement(SpaceSearchFilter filter) {
    List<Long> include = new ArrayList<>(filter.getCategoryIds() != null
            ? new ArrayList<>(filter.getCategoryIds())
            : Collections.emptyList());

    List<Long> exclude = filter.getExcludedCategoryIds() != null
            ? new ArrayList<>(filter.getExcludedCategoryIds())
            : Collections.emptyList();

    // Remove excluded IDs from include list
    include.removeAll(exclude);
    boolean hasInclude = CollectionUtils.isNotEmpty(filter.getCategoryIds());
    boolean hasExclude = CollectionUtils.isNotEmpty(filter.getExcludedCategoryIds());

    if (!hasInclude && !hasExclude) {
      return StringUtils.EMPTY;
    }

    if (hasInclude && hasExclude) {
      return CATEGORY_INCLUDE_EXCLUDE_QUERY.replace("@categoryIds@", StringUtils.join(filter.getCategoryIds(), ","))
                                           .replace("@excludedCategoryIds@",
                                                    StringUtils.join(filter.getExcludedCategoryIds(), ","));
    }

    if (hasInclude) {
      return CATEGORY_IDS_QUERY.replace("@categoryIds@", StringUtils.join(filter.getCategoryIds(), ","));
    }

    return EXCLUDE_CATEGORY_IDS_QUERY.replace("@excludedCategoryIds@", StringUtils.join(filter.getExcludedCategoryIds(), ","));
  }

  private String getPermissionField(SpaceSearchFilter filter) {
    if (filter.isFavorites()) {
      return PERMISSION_FIELD_MEMBER;
    }
    SpaceMembershipStatus status = filter.getStatus();
    if (status == null) {
      return null;
    }
    return switch (status) {
    case MEMBER:
      yield PERMISSION_FIELD_MEMBER;
    case MANAGER:
      yield PERMISSION_FIELD_MANAGER;
    case PENDING:
      yield PERMISSION_FIELD_PENDING;
    case INVITED:
      yield PERMISSION_FIELD_INVITED;
    case PUBLISHER:
      yield PERMISSION_FIELD_PUBLISHER;
    case REDACTOR:
      yield PERMISSION_FIELD_REDACTOR;
    default:
      yield null;
    };
  }

  private Long parseLong(JSONObject hitSource, String key) {
    String value = (String) hitSource.get(key);
    return StringUtils.isBlank(value) ? null : Long.parseLong(value);
  }

  private String buildSortQuery(SpaceSearchFilter filter) {
    if (StringUtils.isBlank(filter.getSortField())) {
      return DEFAULT_SORTING_QUERY;
    }
    String sortFiled = filter.getSortField();
    String sortDirection = filter.getSortDirection();
    return switch (sortFiled) {
    case "date" -> SORTING_QUERY.replace("@sortField@", "lastUpdatedDate").replace("@sortOrder@", sortDirection);
    default -> DEFAULT_SORTING_QUERY;
    };
  }

}
