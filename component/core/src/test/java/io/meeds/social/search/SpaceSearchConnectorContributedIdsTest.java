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
package io.meeds.social.search;

import static io.meeds.social.search.SpaceSearchConnector.CONTRIBUTED_BOOST_PROPERTY;
import static io.meeds.social.search.SpaceSearchConnector.DEFAULT_CONTRIBUTED_BOOST;
import static io.meeds.social.search.SpaceSearchConnector.SEARCH_COUNT_FILE_PATH_PARAM;
import static io.meeds.social.search.SpaceSearchConnector.SEARCH_QUERY_FILE_PATH_PARAM;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.container.xml.ValueParam;

import io.meeds.social.search.model.SpaceSearchFilter;

/**
 * The shape of the contributed ids' clause in the Spaces search and count
 * queries: a fourth entry of the term clause's {@code should}, whose
 * {@code minimum_should_match} stays 1, under {@code must}, in the
 * {@code bool} whose {@code filter} holds the permissions; never in the outer
 * {@code should} of the tags; absent, the query unchanged, when there is no
 * contributed id.
 */
@RunWith(MockitoJUnitRunner.class)
public class SpaceSearchConnectorContributedIdsTest {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private static final String       INDEX         = "space_alias";

  @Mock
  ConfigurationManager              configurationManager;

  @Mock
  ElasticSearchingClient            client;

  @Mock
  InitParams                        initParams;

  @Mock
  PropertiesParam                   param;

  SpaceSearchConnector              connector;

  @Before
  public void setup() throws Exception {
    when(initParams.getPropertiesParam("constructor.params")).thenReturn(param);
    when(param.getProperty("index")).thenReturn(INDEX);
    ValueParam searchPath = mock(ValueParam.class);
    when(initParams.getValueParam(SEARCH_QUERY_FILE_PATH_PARAM)).thenReturn(searchPath);
    when(searchPath.getValue()).thenReturn("spaces-search-query.json");
    ValueParam countPath = mock(ValueParam.class);
    when(initParams.getValueParam(SEARCH_COUNT_FILE_PATH_PARAM)).thenReturn(countPath);
    when(countPath.getValue()).thenReturn("spaces-count-query.json");
    when(configurationManager.getInputStream(anyString())).thenAnswer(invocation -> getClass().getClassLoader()
                                                                                              .getResourceAsStream(invocation.getArgument(0)));
    when(client.sendRequest(anyString(), eq(INDEX))).thenReturn("{\"hits\":{\"hits\":[]}}");
    when(client.countRequest(anyString(), eq(INDEX))).thenReturn("{\"count\":0}");
    connector = new SpaceSearchConnector(configurationManager, client, initParams);
  }

  @Test
  public void theIdClauseIsTheFourthTermEntryUnderMustInTheFilteredBool() throws Exception {
    JsonNode bool = OBJECT_MAPPER.readTree(searchQuery(filter(List.of("12", "34"), null))).get("query").get("bool");

    assertIdClauseInTheTermSlot(bool, List.of("12", "34"), DEFAULT_CONTRIBUTED_BOOST);
    assertTrue("the permissions stay in the same bool's filter", hasPermissions(bool));
    assertFalse("no outer should without tags", bool.has("should"));
  }

  @Test
  public void theCountCarriesTheSameIdClause() throws Exception {
    connector.count(filter(List.of("12"), null));
    ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
    verify(client).countRequest(query.capture(), eq(INDEX));

    JsonNode bool = OBJECT_MAPPER.readTree(query.getValue()).get("query").get("bool");
    assertIdClauseInTheTermSlot(bool, List.of("12"), DEFAULT_CONTRIBUTED_BOOST);
    assertTrue(hasPermissions(bool));
  }

  @Test
  public void withATagTheIdClauseNeverJoinsTheOuterShould() throws Exception {
    JsonNode bool = OBJECT_MAPPER.readTree(searchQuery(filter(List.of("12"), List.of("tagged")))).get("query").get("bool");

    assertIdClauseInTheTermSlot(bool, List.of("12"), DEFAULT_CONTRIBUTED_BOOST);
    assertNotNull(bool.get("should"));
    bool.get("should").forEach(clause -> assertFalse("tags only in the outer should: " + clause, clause.has("ids")));
    assertEquals(1, bool.get("minimum_should_match").asInt());
  }

  @Test
  public void withoutContributedIdsTheQueryIsTheTextOnly() throws Exception {
    String withoutIds = searchQuery(filter(List.of(), null));
    String withNull = searchQuery(filter(null, null));

    assertEquals(withoutIds, withNull);
    assertFalse(withoutIds.contains("\"ids\""));
    JsonNode should = OBJECT_MAPPER.readTree(withoutIds).get("query").get("bool").get("must").get("bool").get("should");
    assertEquals(3, should.size());
  }

  @Test
  public void anIdIsWrittenAsAJsonString() throws Exception {
    String forged = "1\"]}},{\"match_all\":{}}]}},\"x\":[\"";

    JsonNode bool = OBJECT_MAPPER.readTree(searchQuery(filter(List.of(forged), null))).get("query").get("bool");

    assertIdClauseInTheTermSlot(bool, List.of(forged), DEFAULT_CONTRIBUTED_BOOST);
  }

  @Test
  public void theBoostIsReadFromTheConstructorParams() throws Exception {
    when(param.getProperty(CONTRIBUTED_BOOST_PROPERTY)).thenReturn("2.5");
    connector = new SpaceSearchConnector(configurationManager, client, initParams);

    JsonNode bool = OBJECT_MAPPER.readTree(searchQuery(filter(List.of("12"), null))).get("query").get("bool");

    assertIdClauseInTheTermSlot(bool, List.of("12"), 2.5d);
  }

  @Test
  public void anInvalidBoostGivesTheDefault() {
    assertEquals(DEFAULT_CONTRIBUTED_BOOST, SpaceSearchConnector.parseContributedBoost(null), 0d);
    assertEquals(DEFAULT_CONTRIBUTED_BOOST, SpaceSearchConnector.parseContributedBoost(" "), 0d);
    assertEquals(DEFAULT_CONTRIBUTED_BOOST, SpaceSearchConnector.parseContributedBoost("high"), 0d);
    assertEquals(DEFAULT_CONTRIBUTED_BOOST, SpaceSearchConnector.parseContributedBoost("0.05"), 0d);
    assertEquals(DEFAULT_CONTRIBUTED_BOOST, SpaceSearchConnector.parseContributedBoost("10.5"), 0d);
    assertEquals(0.1d, SpaceSearchConnector.parseContributedBoost("0.1"), 0d);
    assertEquals(10d, SpaceSearchConnector.parseContributedBoost(" 10 "), 0d);
  }

  private String searchQuery(SpaceSearchFilter filter) {
    connector.search(filter, 0, 10);
    ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
    verify(client, org.mockito.Mockito.atLeastOnce()).sendRequest(query.capture(), eq(INDEX));
    List<String> queries = query.getAllValues();
    return queries.get(queries.size() - 1);
  }

  private static void assertIdClauseInTheTermSlot(JsonNode bool, List<String> ids, double boost) {
    JsonNode term = bool.get("must").get("bool");
    assertEquals("the term slot keeps minimum_should_match 1", 1, term.get("minimum_should_match").asInt());
    JsonNode should = term.get("should");
    assertEquals(4, should.size());
    JsonNode idsClause = should.get(3).get("ids");
    assertNotNull("the fourth term entry is the id clause: " + should, idsClause);
    List<String> values = new ArrayList<>();
    idsClause.get("values").forEach(value -> values.add(value.asString()));
    assertEquals(ids, values);
    assertEquals(boost, idsClause.get("boost").asDouble(), 0d);
  }

  private static boolean hasPermissions(JsonNode bool) {
    for (JsonNode clause : bool.get("filter")) {
      JsonNode terms = clause.get("terms");
      if (terms != null && terms.has("permissions")) {
        return true;
      }
    }
    return false;
  }

  private static SpaceSearchFilter filter(List<String> contributedIds, List<String> tagNames) {
    return new SpaceSearchFilter("viewer",
                                 1L,
                                 null,
                                 List.of(),
                                 null,
                                 null,
                                 "acme",
                                 false,
                                 tagNames,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 contributedIds);
  }

}
