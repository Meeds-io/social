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

import static io.meeds.social.search.SpaceSearchConnector.SEARCH_COUNT_FILE_PATH_PARAM;
import static io.meeds.social.search.SpaceSearchConnector.SEARCH_QUERY_FILE_PATH_PARAM;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import org.exoplatform.commons.search.es.client.ElasticIndexingAuditTrail;
import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.social.core.jpa.search.SpaceIndexingServiceConnector;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.tag.TagService;

import io.meeds.social.search.model.SpaceSearchFilter;
import io.meeds.social.search.model.SpaceSearchResult;

/**
 * The contributed ids of the Spaces unified search, evaluated by Elasticsearch
 * itself: the queries {@link SpaceSearchConnector} builds, sent by the
 * platform's {@link ElasticSearchingClient}, against spaces indexed with the
 * index settings and the mapping the platform creates, as
 * {@link SpaceIndexingServiceConnector} builds their documents. The searched
 * text matches no space's name, so a space is found only through its
 * contributed id; the id clause sits under {@code must}, inside the
 * {@code bool} whose {@code filter} holds the permissions, so a contributed
 * space is returned and counted only when the spaces listing shows it to the
 * viewer: a hidden space only to its members, its template's managers and
 * super managers. A listed space is shown to anyone, so whether a non-member
 * finds it by a value depends on the contributor giving them its id, which
 * forms does not (its keys on a space's values are its members' and the
 * administrators'). These pins carry the Spaces section's security: no
 * narrowing stands behind them.
 * <p>
 * Opt-in: the default build runs no {@code *IT} class. Run it against an
 * Elasticsearch of the platform's version with
 * {@code mvn -pl component/core -Prun-its verify -Dtest=none -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=SpaceSearchConnectorContributedIdsIT -Dfailsafe.failIfNoSpecifiedTests=false -Des.it.url=http://127.0.0.1:9200};
 * it creates an index of its own, named {@code d1_space_it_<millis>}, and
 * deletes it.
 */
public class SpaceSearchConnectorContributedIdsIT {

  private static final String         ES_URL        = System.getProperty("exo.es.search.server.url",
                                                                         "http://127.0.0.1:9200");

  private static final String         INDEX         = "d1_space_it_" + System.currentTimeMillis();

  private static final HttpClient     HTTP          = HttpClient.newHttpClient();

  /** A text no space name or description holds: only an id finds a space */
  private static final String         VALUE_TERM    = "zzqq";

  private static final long           TEMPLATE_ID   = 7L;

  /** Hidden space of template 7, whose only member is MEMBER */
  private static final String         HIDDEN        = "2001";

  /** Open (listed) space, whose only member is MEMBER */
  private static final String         OPEN          = "2002";

  /** Hidden space of no template, with no member any viewer here is */
  private static final String         OTHER_HIDDEN  = "2003";

  /** Open space carrying the tag {@link #TAG} */
  private static final String         TAGGED        = "2004";

  /** An id no space has */
  private static final String         UNKNOWN       = "999999";

  private static final String         TAG           = "itdonetag";

  private static final String         MEMBER        = "member";

  private static final String         INVITED       = "invited";

  private static final String         PENDING       = "pending";

  private static final String         OUTSIDER      = "outsider";

  private static final String         TEMPLATE_ADMIN = "tadmin";

  private static final String         SUPER_MANAGER = "super";

  private static SpaceSearchConnector searchConnector;

  @BeforeClass
  public static void indexSpaces() throws Exception {
    SpaceService spaceService = mock(SpaceService.class);
    MetadataService metadataService = mock(MetadataService.class);
    Map<String, Space> spaces = Map.of(HIDDEN, space(HIDDEN, "Orbital Hidden", Space.HIDDEN, TEMPLATE_ID),
                                       OPEN, space(OPEN, "Acme Open", Space.PRIVATE, 0),
                                       OTHER_HIDDEN, space(OTHER_HIDDEN, "Nebula Secret", Space.HIDDEN, 0),
                                       TAGGED, space(TAGGED, "Tagged Board", Space.PRIVATE, 0));
    spaces.get(OTHER_HIDDEN).setMembers(new String[] { "somebody" });
    spaces.forEach((id, space) -> when(spaceService.getSpaceById(id)).thenReturn(space));
    when(metadataService.getMetadataItemsByObject(any(MetadataObject.class))).thenAnswer(invocation -> {
      MetadataObject object = invocation.getArgument(0);
      return TAGGED.equals(object.getId()) ? List.of(tagItem(TAG)) : List.of();
    });

    InitParams indexingParams = new InitParams();
    PropertiesParam indexingProperties = new PropertiesParam();
    indexingProperties.setName("constructor.params");
    indexingProperties.setProperty("index_alias", INDEX);
    indexingProperties.setProperty("index_current", INDEX);
    indexingParams.addParam(indexingProperties);
    SpaceIndexingServiceConnector indexingConnector = new SpaceIndexingServiceConnector(spaceService,
                                                                                        mock(SpaceStorage.class),
                                                                                        metadataService,
                                                                                        indexingParams);

    send("PUT", "/" + INDEX, "{\"settings\": " + indexSettings() + ", \"mappings\": " + indexingConnector.getMapping() + "}");
    for (String id : spaces.keySet()) {
      send("PUT", "/" + INDEX + "/_doc/" + id + "?refresh=wait_for", indexingConnector.create(id).toJSON());
    }

    searchConnector = new SpaceSearchConnector(configurationManager(),
                                               new ElasticSearchingClient(new ElasticIndexingAuditTrail()),
                                               searchParams());
  }

  @AfterClass
  public static void deleteIndex() throws Exception {
    send("DELETE", "/" + INDEX, null);
  }

  /** A member of the hidden space finds it, and the open one, by a value */
  @Test
  public void aMemberFindsTheirHiddenAndOpenSpacesByAValue() {
    assertFound(viewer(MEMBER), List.of(HIDDEN, OPEN), HIDDEN, OPEN);
  }

  /** A template admin finds the hidden space of their template by a value */
  @Test
  public void aTemplateAdminFindsTheHiddenSpaceOfTheirTemplateByAValue() {
    assertFound(new SpaceSearchFilter(TEMPLATE_ADMIN, 0, null, List.of(TEMPLATE_ID), null, null, VALUE_TERM, false, null,
                                      null, null, null, null, null, List.of(HIDDEN)),
                HIDDEN);
  }

  /**
   * A super manager, which a platform administrator is even when a member of
   * no space, finds the hidden and the open space by a value
   */
  @Test
  public void aSuperManagerFindsTheHiddenAndTheOpenSpaceByAValue() {
    assertFound(new SpaceSearchFilter(SUPER_MANAGER, 0, null, List.of(0L), null, null, VALUE_TERM, false, null, null,
                                      null, null, null, null, List.of(HIDDEN, OPEN)),
                HIDDEN,
                OPEN);
  }

  /**
   * The security pin: a viewer only invited to the hidden space, one whose
   * request to join is pending and a plain non-member never get it from a
   * contributed id, and their count is 0
   */
  @Test
  public void aContributedHiddenSpaceIsNeverReturnedToWhoMayNotOpenIt() {
    for (String username : List.of(INVITED, PENDING, OUTSIDER)) {
      assertFound(viewer(username), List.of(HIDDEN));
    }
  }

  /** An unopenable or unknown contributed id gives no hit and a count of 0 */
  @Test
  public void anUnopenableOrUnknownContributedIdGivesNothing() {
    assertFound(viewer(MEMBER), List.of(OTHER_HIDDEN, UNKNOWN));
    assertFound(viewer(OUTSIDER), List.of(OTHER_HIDDEN));
  }

  /**
   * A plain non-member, to whom forms gives no id, finds the open space by its
   * name only
   */
  @Test
  public void aPlainNonMemberFindsTheOpenSpaceByItsNameOnly() {
    assertFound(viewer(OUTSIDER), List.of());
    assertFound(new SpaceSearchFilter(OUTSIDER, 0, null, List.of(), null, null, "Acme", false, null, null, null, null,
                                      null, null, List.of()),
                OPEN);
  }

  /**
   * The tag pin: with a tag selected, a contributed id of an untagged space is
   * not returned, the id clause never satisfying the tag condition
   */
  @Test
  public void aContributedIdNeverSatisfiesTheTagCondition() {
    assertFound(new SpaceSearchFilter(MEMBER, 0, null, List.of(), null, null, VALUE_TERM, false, List.of(TAG), null, null,
                                      null, null, null, List.of(OPEN, TAGGED)),
                TAGGED);
  }

  private static void assertFound(SpaceSearchFilter filter, String... expectedIds) {
    List<String> found = searchConnector.search(filter, 0, 20)
                                        .stream()
                                        .map(SpaceSearchResult::getId)
                                        .map(String::valueOf)
                                        .sorted()
                                        .toList();
    assertEquals(filter.getUsername() + " " + filter.getContributedIds(), List.of(expectedIds).stream().sorted().toList(), found);
    assertEquals(filter.getUsername() + " count", expectedIds.length, searchConnector.count(filter));
  }

  /**
   * The filter of a viewer who manages no space template, searching the text
   * that matches no space name
   */
  private static SpaceSearchFilter viewer(String username) {
    return new SpaceSearchFilter(username, 0, null, List.of(), null, null, VALUE_TERM, false, null, null, null, null, null,
                                 null, List.of());
  }

  private static void assertFound(SpaceSearchFilter viewer, List<String> contributedIds, String... expectedIds) {
    viewer.setContributedIds(contributedIds);
    assertFound(viewer, expectedIds);
  }

  private static Space space(String id, String displayName, String visibility, long templateId) {
    Space space = new Space();
    space.setId(id);
    space.setPrettyName(displayName.toLowerCase().replace(' ', '_'));
    space.setDisplayName(displayName);
    space.setVisibility(visibility);
    space.setRegistration(Space.VALIDATION);
    space.setTemplateId(templateId);
    space.setMembers(new String[] { MEMBER });
    space.setManagers(new String[] { MEMBER });
    space.setInvitedUsers(new String[] { INVITED });
    space.setPendingUsers(new String[] { PENDING });
    return space;
  }

  private static MetadataItem tagItem(String name) {
    Metadata metadata = mock(Metadata.class);
    when(metadata.getName()).thenReturn(name);
    when(metadata.getTypeName()).thenReturn(TagService.METADATA_TYPE.getName());
    MetadataItem item = mock(MetadataItem.class);
    when(item.getMetadata()).thenReturn(metadata);
    when(item.getMetadataTypeName()).thenReturn(TagService.METADATA_TYPE.getName());
    return item;
  }

  /** The production query templates, as the core tests' resources copy them */
  private static ConfigurationManager configurationManager() throws Exception {
    ConfigurationManager configurationManager = mock(ConfigurationManager.class);
    when(configurationManager.getInputStream(anyString())).thenAnswer(invocation -> SpaceSearchConnectorContributedIdsIT.class.getClassLoader()
                                                                                                                              .getResourceAsStream(invocation.getArgument(0)));
    return configurationManager;
  }

  private static InitParams searchParams() {
    InitParams params = new InitParams();
    PropertiesParam properties = new PropertiesParam();
    properties.setName("constructor.params");
    properties.setProperty("index", INDEX);
    params.addParam(properties);
    params.addParam(valueParam(SEARCH_QUERY_FILE_PATH_PARAM, "spaces-search-query.json"));
    params.addParam(valueParam(SEARCH_COUNT_FILE_PATH_PARAM, "spaces-count-query.json"));
    return params;
  }

  private static ValueParam valueParam(String name, String value) {
    ValueParam param = new ValueParam();
    param.setName(name);
    param.setValue(value);
    return param;
  }

  /**
   * The platform's index settings (commons-search), its placeholders filled
   * for a single node
   */
  private static String indexSettings() throws IOException {
    try (InputStream settings = ElasticSearchingClient.class.getClassLoader()
                                                            .getResourceAsStream("es-default-index-settings.json")) {
      String json = new String(settings.readAllBytes(), StandardCharsets.UTF_8);
      return json.replace("shard.number", "1").replace("replica.number", "0").replace("max_regex.length", "1000");
    }
  }

  /** Sends one request to this test's own index, never to another */
  private static String send(String method, String path, String body) throws IOException, InterruptedException {
    assertTrue("only this test's index is touched: " + path, path.startsWith("/" + INDEX));
    HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(ES_URL + path)).header("Content-Type", "application/json");
    request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
    HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    assertTrue(method + " " + path + " answered " + response.statusCode() + ": " + response.body(),
               response.statusCode() < 300);
    return response.body();
  }
}
