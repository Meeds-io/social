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
package org.exoplatform.social.core.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.MockitoJUnitRunner;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.commons.utils.IOUtil;
import org.exoplatform.commons.utils.PropertyManager;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.social.core.activity.filter.ActivitySearchFilter;
import org.exoplatform.social.core.activity.model.ActivitySearchResult;
import org.exoplatform.social.core.activity.model.ActivityStream.Type;
import org.exoplatform.social.core.activity.model.ActivityStreamImpl;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.search.ActivitySearchConnector;
import org.exoplatform.social.core.jpa.search.ActivitySearchProcessor;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.storage.api.ActivityStorage;
import org.exoplatform.social.metadata.MetadataService;

import lombok.SneakyThrows;

@RunWith(MockitoJUnitRunner.class)
public class ActivitySearchConnectorTest {

  /**
   * A strict JSON parser: content after the request's closing brace is an
   * error, as it is by default in Jackson 3
   */
  private static final ObjectMapper STRICT_MAPPER = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

  private static final String ES_INDEX         = "activity_alias";

  public static final String  FAKE_ES_QUERY    =
                                            "{offset: @offset@, limit: @limit@, @term_query@ permissions: @permissions@}";

  @Mock
  ActivitySearchProcessor     activitySearchProcessor;

  @Mock
  IdentityManager             identityManager;

  @Mock
  MetadataService             metadataService;

  @Mock
  ActivityStorage             activityStorage;

  @Mock
  ConfigurationManager        configurationManager;

  @Mock
  ElasticSearchingClient      client;

  String                      searchResult     = null;

  boolean                     developpingValue = false;

  @Before
  public void setUp() throws Exception {// NOSONAR
    searchResult = IOUtil.getStreamContentAsString(getClass().getClassLoader()
                                                             .getResourceAsStream("activities-search-result.json"));

    try {
      Mockito.reset(configurationManager);
      when(configurationManager.getInputStream("FILE_PATH")).thenReturn(new ByteArrayInputStream(FAKE_ES_QUERY.getBytes()));
    } catch (Exception e) {
      throw new IllegalStateException("Error retrieving ES Query content", e);
    }
    developpingValue = PropertyManager.isDevelopping();
    PropertyManager.setProperty(PropertyManager.DEVELOPING, "false");
    PropertyManager.refresh();
  }

  @After
  public void tearDown() {
    PropertyManager.setProperty(PropertyManager.DEVELOPING, String.valueOf(developpingValue));
    PropertyManager.refresh();
  }

  @Test
  public void testSearchArguments() {
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());

    ActivitySearchFilter filter = new ActivitySearchFilter("term");
    try {
      activitySearchConnector.search(null, filter, 0, 10);
      fail("Should throw IllegalArgumentException: viewer identity is mandatory");
    } catch (IllegalArgumentException e) {
      // Expected
    }
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn("1");
    try {
      activitySearchConnector.search(identity, null, 0, 10);
      fail("Should throw IllegalArgumentException: filter is mandatory");
    } catch (IllegalArgumentException e) {
      // Expected
    }
    try {
      activitySearchConnector.search(identity, filter, -1, 10);
      fail("Should throw IllegalArgumentException: offset should be positive");
    } catch (IllegalArgumentException e) {
      // Expected
    }
    try {
      activitySearchConnector.search(identity, filter, 0, -1);
      fail("Should throw IllegalArgumentException: limit should be positive");
    } catch (IllegalArgumentException e) {
      // Expected
    }
  }

  @Test
  public void testSearchNoResult() {
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());

    ActivitySearchFilter filter = new ActivitySearchFilter("term");
    HashSet<Long> permissions = new HashSet<>(Arrays.asList(10L, 20L, 30L));
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn("1");
    lenient().when(activityStorage.getStreamFeedOwnerIds(eq(identity))).thenReturn(permissions);
    String expectedESQuery = FAKE_ES_QUERY.replaceAll("@term_query@",
                                                      ActivitySearchConnector.SEARCH_QUERY_TERM.replace("@term@",
                                                                                                        filter.getTerm())
                                                                                               .replace("@fuzziness@",
                                                                                                        ActivitySearchConnector.SINGLE_WORD_FUZZINESS))
                                          .replaceAll("@permissions@", StringUtils.join(permissions, ","))
                                          .replaceAll("@offset@", "0")
                                          .replaceAll("@limit@", "10");
    when(client.sendRequest(expectedESQuery, ES_INDEX)).thenReturn("{}");

    List<ActivitySearchResult> result = activitySearchConnector.search(identity, filter, 0, 10);
    assertNotNull(result);
    assertEquals(0, result.size());
  }

  @Test
  public void testSearchWithResult() {
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());

    ActivitySearchFilter filter = new ActivitySearchFilter("term");
    HashSet<Long> permissions = new HashSet<>(Arrays.asList(10L, 20L, 30L));
    Identity identity = mock(Identity.class);
    when(identity.getId()).thenReturn("1");
    when(activityStorage.getStreamFeedOwnerIds(identity)).thenReturn(permissions);
    String expectedESQuery = FAKE_ES_QUERY.replaceAll("@term_query@",
                                                      ActivitySearchConnector.SEARCH_QUERY_TERM.replace("@term@",
                                                                                                        filter.getTerm())
                                                                                               .replace("@fuzziness@",
                                                                                                        ActivitySearchConnector.SINGLE_WORD_FUZZINESS))
                                          .replaceAll("@permissions@", StringUtils.join(permissions, ","))
                                          .replaceAll("@offset@", "0")
                                          .replaceAll("@limit@", "10");
    when(client.sendRequest(expectedESQuery, ES_INDEX)).thenReturn(searchResult);

    ExoSocialActivityImpl activity = new ExoSocialActivityImpl();
    activity.setId("3");
    activity.setParentId("2");
    activity.setParentCommentId("5");
    activity.setType("type");
    activity.setPosterId("posterId");
    activity.setPostedTime(1234L);
    activity.setUpdated(4321L);

    ActivityStreamImpl activityStream = new ActivityStreamImpl();
    activity.setActivityStream(activityStream);
    activityStream.setId("id");
    activityStream.setPrettyId("prettyId");
    activityStream.setType(Type.USER);

    Identity streamOwner = new Identity("streamOwner");
    Identity poster = new Identity("posterId");
    when(identityManager.getOrCreateIdentity(Type.USER.getProviderId(), "prettyId")).thenReturn(streamOwner);
    when(identityManager.getIdentity("posterId")).thenReturn(poster);

    when(activityStorage.getActivity("3")).thenReturn(activity);

    List<ActivitySearchResult> result = activitySearchConnector.search(identity, filter, 0, 10);
    assertNotNull(result);
    assertEquals(1, result.size());

    ActivitySearchResult activitySearchResult = result.iterator().next();
    assertEquals(3L, activitySearchResult.getId());
    assertEquals("type", activitySearchResult.getType());
    assertEquals(poster, activitySearchResult.getPoster());
    assertEquals(1234L, activitySearchResult.getPostedTime());
    assertEquals(4321L, activitySearchResult.getLastUpdatedTime());
    assertEquals(streamOwner, activitySearchResult.getStreamOwner());
    assertNull(activitySearchResult.getExcerpts());

    ActivitySearchResult commentSearchResult = activitySearchResult.getComment();
    assertNotNull(commentSearchResult);
    assertEquals(6L, commentSearchResult.getId());
    assertEquals("exosocial:spaces", commentSearchResult.getType());
    assertNull(commentSearchResult.getPoster());
    assertEquals(1592227545758L, commentSearchResult.getPostedTime());
    assertEquals(1592227545759L, commentSearchResult.getLastUpdatedTime());
    assertNull(commentSearchResult.getStreamOwner());
  }

  @Test
  public void testSearchWithIdentityResult() throws IOException {// NOSONAR
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());

    ActivitySearchFilter filter = new ActivitySearchFilter("John");
    HashSet<Long> permissions = new HashSet<>(Arrays.asList(10L, 20L, 30L));
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn("1");
    when(activityStorage.getStreamFeedOwnerIds(identity)).thenReturn(permissions);
    String expectedESQuery = FAKE_ES_QUERY.replaceAll("@term_query@",
                                                      ActivitySearchConnector.SEARCH_QUERY_TERM.replace("@term@",
                                                                                                        filter.getTerm())
                                                                                               .replace("@fuzziness@",
                                                                                                        ActivitySearchConnector.SINGLE_WORD_FUZZINESS))
                                          .replaceAll("@permissions@", StringUtils.join(permissions, ","))
                                          .replaceAll("@offset@", "0")
                                          .replaceAll("@limit@", "10");
    searchResult = IOUtil.getStreamContentAsString(getClass().getClassLoader()
                                                             .getResourceAsStream("activities-search-result-by-identity.json"));
    when(client.sendRequest(expectedESQuery, ES_INDEX)).thenReturn(searchResult);

    ExoSocialActivityImpl activity = new ExoSocialActivityImpl();
    activity.setId("7");
    activity.setType("activity-type");
    activity.setPosterId("7");
    activity.setPostedTime(1234L);
    activity.setUpdated(4321L);

    Identity streamOwner = new Identity("streamOwner");
    streamOwner.setId("10");
    Identity poster = new Identity("posterId");
    lenient().when(identityManager.getOrCreateIdentity(Type.USER.getProviderId(), "prettyId")).thenReturn(streamOwner);
    when(identityManager.getIdentity("2")).thenReturn(poster);
    when(identityManager.getIdentity("10")).thenReturn(streamOwner);

    lenient().when(activityStorage.getActivity(eq("7"))).thenReturn(activity);

    List<ActivitySearchResult> result = activitySearchConnector.search(identity, filter, 0, 10);
    assertNotNull(result);
    assertEquals(1, result.size());

    ActivitySearchResult activitySearchResult = result.iterator().next();
    assertEquals(7L, activitySearchResult.getId());
    assertEquals("activity-type", activitySearchResult.getType());
    assertEquals(poster, activitySearchResult.getPoster());
    assertEquals(1234L, activitySearchResult.getPostedTime());
    assertEquals(4321L, activitySearchResult.getLastUpdatedTime());
    assertNotNull(activitySearchResult.getExcerpts());
    assertEquals(0, activitySearchResult.getExcerpts().size());
    assertEquals(streamOwner, activitySearchResult.getStreamOwner());
  }
  
  @Test
  public void testSearchInSpaceResult() throws IOException {// NOSONAR
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());

    ActivitySearchFilter filter = new ActivitySearchFilter("John");
    Long allowedSpaceStreamOwnerId = 10L;
    Long notAllowedSpaceStreamOwnerId = 20L;
    List<Long> spaceIdentityIds = new ArrayList<>();
    spaceIdentityIds.add(allowedSpaceStreamOwnerId);
    filter.setSpaceIdentityIds(spaceIdentityIds);
    HashSet<Long> permissions = new HashSet<>(Arrays.asList(1L, 2L, 10L));
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn("1");
    when(activityStorage.getStreamFeedOwnerIds(identity)).thenReturn(permissions);

    searchResult =
                 IOUtil.getStreamContentAsString(Objects.requireNonNull(getClass().getClassLoader()
                                                                                  .getResourceAsStream("activities-search-result-by-identity.json")));
    when(client.sendRequest(Mockito.any(String.class), eq(ES_INDEX))).thenReturn(searchResult);

    List<ActivitySearchResult> result = activitySearchConnector.search(identity, filter, 0, 10);
    assertNotNull(result);
    assertEquals(1, result.size());

    spaceIdentityIds.clear();
    spaceIdentityIds.add(notAllowedSpaceStreamOwnerId);
    result = activitySearchConnector.search(identity, filter, 0, 10);
    assertNotNull(result);
    assertEquals(0, result.size());
  }

  /**
   * The typed text reaches the analyzed queries as typed, Latin diacritics
   * removed, escaped for JSON only: no character of it is query syntax, and
   * the field's search analyzer tokenizes it the way the index was.
   */
  @Test
  public void testSearchWritesTheTypedTextInTheAnalyzedQueries() {
    assertEquals("test\"", searchedQueryText("test\""));
    assertEquals("test\\", searchedQueryText("test\\"));
    assertEquals("a/b", searchedQueryText("a/b"));
    assertEquals("@limit@", searchedQueryText("@limit@"));
    assertEquals("@fuzziness@ @term@", searchedQueryText("@fuzziness@ @term@"));
    assertEquals("@fuzziness@", searchedQueryText("@fuzziness@"));
    assertEquals("#release\"", searchedQueryText("#release\""));
    assertEquals("test-tes", searchedQueryText("tést-tés"));
    assertEquals("test-t", searchedQueryText("tést-t"));
    assertEquals("test-test tes", searchedQueryText("test-test tés"));
    assertEquals("www.meeds.io test_test 3.14", searchedQueryText("www.meeds.io test_test 3.14"));
    assertEquals("l'equipe", searchedQueryText("l'équipe"));
    assertEquals("\u0939\u093f\u0928\u094d\u0926\u0940", searchedQueryText("\u0939\u093f\u0928\u094d\u0926\u0940"));
    assertEquals("\ud55c\uad6d\uc5b4 \u304c\u3063\u3053\u3046", searchedQueryText("\ud55c\uad6d\uc5b4 \u304c\u3063\u3053\u3046"));
    assertEquals("Tests\t\r\ntes\u3000x", searchedQueryText("Tests\t\r\ntes\u3000x"));
    assertEquals("(test) AND {x} OR [y] ^~*?:+-=&|><!", searchedQueryText(" (test) AND {x} OR [y] ^~*?:+-=&|><! "));
    assertEquals("\" \\ /", searchedQueryText("\" \\ /"));
  }

  /**
   * The three clauses of the term query: every token required and the last
   * one a prefix, one edit on the word of a one-word text, the phrase
   * boosted. What each clause matches is the engine's: a text with no token
   * matches nothing (checked on Elasticsearch 8.13.4, not by this suite).
   */
  @Test
  public void testSearchTermQueryClauses() {
    JsonNode request = searchRequest(new ActivitySearchFilter("test"));
    JsonNode termQuery = request.at("/query/bool/must/bool");
    assertEquals(request.toString(), 1, termQuery.get("minimum_should_match").asInt());
    JsonNode clauses = termQuery.get("should");
    assertEquals(request.toString(), 3, clauses.size());
    for (JsonNode clause : clauses) {
      JsonNode multiMatch = clause.get("multi_match");
      assertEquals("test", multiMatch.get("query").asText());
      assertEquals("body", multiMatch.get("fields").get(0).asText());
      assertEquals("posterName", multiMatch.get("fields").get(1).asText());
    }
    JsonNode prefix = clauses.get(0).get("multi_match");
    assertEquals("bool_prefix", prefix.get("type").asText());
    assertEquals("and", prefix.get("operator").asText());
    assertTrue(prefix.toString(), prefix.get("fuzziness") == null);
    JsonNode fuzzy = clauses.get(1).get("multi_match");
    assertEquals("best_fields", fuzzy.get("type").asText());
    assertEquals("and", fuzzy.get("operator").asText());
    assertEquals("AUTO:2,1000", fuzzy.get("fuzziness").asText());
    JsonNode phrase = clauses.get(2).get("multi_match");
    assertEquals("phrase", phrase.get("type").asText());
    assertEquals(1, phrase.get("slop").asInt());
    assertEquals(5, phrase.get("boost").asInt());
    assertTrue(request.toString(), request.at("/query/bool/must/query_string").isMissingNode());
  }

  /**
   * A tag is an exact value: it is written as typed, escaped for JSON, and a
   * placeholder name in it is not replaced by the template's value (the
   * template is filled in one pass).
   */
  @Test
  public void testSearchWritesTagsAsExactEscapedValues() {
    ActivitySearchFilter filter = new ActivitySearchFilter(null,
                                                           Arrays.asList("release\"", "@limit@", "a\\b"),
                                                           null,
                                                           null,
                                                           false,
                                                           null,
                                                           null);
    JsonNode request = searchRequest(filter);
    JsonNode should = request.at("/query/bool/should");
    assertEquals(request.toString(), 3, should.size());
    assertEquals("release\"", should.get(0).at("/term/metadatas.tags.metadataName.keyword/value").asText());
    assertEquals("@limit@", should.get(1).at("/term/metadatas.tags.metadataName.keyword/value").asText());
    assertEquals("a\\b", should.get(2).at("/term/metadatas.tags.metadataName.keyword/value").asText());
    assertEquals(1, request.at("/query/bool/minimum_should_match").asInt());
    assertEquals("10", request.get("size").asText());
    assertEquals("0", request.get("from").asText());
    assertTrue(request.toString(), request.at("/query/bool/must").isMissingNode());
  }

  /**
   * One edit is allowed on each token of two letters or more when the text is
   * one word (a single letter is matched exactly), on tokens of five letters
   * or more when the text holds whitespace.
   */
  @Test
  public void testSearchAllowsOneEditOnShortWordsOfAOneWordTextOnly() {
    assertEquals("AUTO:2,1000", searchedFuzziness("tset"));
    assertEquals("AUTO:2,1000", searchedFuzziness("www.meeds.io"));
    assertEquals("AUTO:2,1000", searchedFuzziness("test-test"));
    assertEquals("AUTO:2,1000", searchedFuzziness("a/b"));
    assertEquals("AUTO:5,1000", searchedFuzziness("test tes"));
    assertEquals("AUTO:5,1000", searchedFuzziness("a\tb"));
    assertEquals("AUTO:5,1000", searchedFuzziness("\u0939\u093f\u0928\u094d\u0926\u0940\u3000x"));
  }

  private String searchedFuzziness(String term) {
    JsonNode request = searchRequest(new ActivitySearchFilter(term));
    return request.at("/query/bool/must/bool/should/1/multi_match/fuzziness").asText();
  }

  private String searchedQueryText(String term) {
    JsonNode request = searchRequest(new ActivitySearchFilter(term));
    JsonNode clauses = request.at("/query/bool/must/bool/should");
    assertEquals(request.toString(), 3, clauses.size());
    String text = clauses.get(0).at("/multi_match/query").asText();
    assertEquals(text, clauses.get(1).at("/multi_match/query").asText());
    assertEquals(text, clauses.get(2).at("/multi_match/query").asText());
    assertEquals(request.toString(), "10", request.get("size").asText());
    return text;
  }

  /**
   * Runs a search on the shipped query template and returns the request sent
   * to Elasticsearch, parsed by a strict JSON parser
   */
  @SneakyThrows
  private JsonNode searchRequest(ActivitySearchFilter filter) {
    try {
      when(configurationManager.getInputStream("FILE_PATH")).thenReturn(getClass().getClassLoader()
                                                                                  .getResourceAsStream("activities-search-query.json"));
    } catch (Exception e) {
      throw new IllegalStateException("Error retrieving ES Query content", e);
    }
    ActivitySearchConnector activitySearchConnector = new ActivitySearchConnector(activitySearchProcessor,
                                                                                  identityManager,
                                                                                  activityStorage,
                                                                                  configurationManager,
                                                                                  client,
                                                                                  getParams());
    Identity identity = mock(Identity.class);
    lenient().when(identity.getId()).thenReturn("1");
    when(activityStorage.getStreamFeedOwnerIds(identity)).thenReturn(new HashSet<>(Arrays.asList(10L, 20L)));
    when(client.sendRequest(anyString(), eq(ES_INDEX))).thenReturn("{}");
    assertEquals(0, activitySearchConnector.search(identity, filter, 0, 10).size());
    ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
    verify(client).sendRequest(query.capture(), eq(ES_INDEX));
    Mockito.reset(client);
    return STRICT_MAPPER.readTree(query.getValue());
  }

  private InitParams getParams() {
    InitParams params = new InitParams();
    PropertiesParam propertiesParam = new PropertiesParam();
    propertiesParam.setName("constructor.params");
    propertiesParam.setProperty("index", ES_INDEX);

    ValueParam valueParam = new ValueParam();
    valueParam.setName("query.file.path");
    valueParam.setValue("FILE_PATH");

    params.addParameter(propertiesParam);
    params.addParameter(valueParam);
    return params;
  }

}
