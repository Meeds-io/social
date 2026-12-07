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
package org.exoplatform.social.core.jpa.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import io.meeds.social.identity.permission.service.UserPermissionService;
import io.meeds.social.translation.service.TranslationService;

import org.exoplatform.commons.search.es.client.ElasticIndexingAuditTrail;
import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.storage.dao.ConnectionDAO;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;

/**
 * The enrollment filters of the users list, evaluated by Elasticsearch itself:
 * the queries {@link ProfileSearchConnector} builds, sent by the platform's
 * {@link ElasticSearchingClient}, against profiles indexed with the index
 * settings and the mapping the platform creates, as
 * {@link ProfileIndexingServiceConnector} builds their documents. The users
 * list answers through Elasticsearch when a name is searched, and through the
 * database otherwise, as the Pending Users tabs do: with a name, its
 * "not enrolled" and "enrolled" filters of never connected accounts and its
 * "no enrollment possible" filter count and list External accounts like the
 * others, as their database queries do. The e-mail search is evaluated the same
 * way: an administrator's matches every address, any other viewer's the
 * addresses their owners leave shown while the platform displays them, which
 * the {@code emailShown} field of the document and the e-mail property of the
 * platform decide.
 * <p>
 * Opt-in: the default build runs no {@code *IT} class. Run it against an
 * Elasticsearch of the platform's version with
 * {@code mvn -pl component/core -Prun-its verify -Dtest=none -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=ProfileSearchConnectorElasticsearchIT -Dfailsafe.failIfNoSpecifiedTests=false -Des.it.url=http://127.0.0.1:9200};
 * it creates an index of its own and deletes it.
 */
public class ProfileSearchConnectorElasticsearchIT {

  private static final String                 ES_URL     = System.getProperty("exo.es.search.server.url",
                                                                              "http://127.0.0.1:9200");

  private static final String                 INDEX      = "profile_it_" + System.currentTimeMillis();

  /** Created from the mapping the platform created before the {@code emailShown} field existed */
  private static final String                 EXISTING_INDEX = INDEX + "_existing";

  private static final long                   NOW        = System.currentTimeMillis();

  private static final HttpClient             HTTP       = HttpClient.newHttpClient();

  /** Never invited, never signed in */
  private static final String                 ALICE_INT  = "1001";

  /** External, never invited, never signed in */
  private static final String                 BOB_EXT    = "1002";

  /** External, invited, never signed in */
  private static final String                 CAROL_EXT  = "1003";

  /** External, never invited, signed in */
  private static final String                 DAVE_EXT   = "1004";

  /** Invited, then signed in */
  private static final String                 ERIN_INT   = "1005";

  /** Leaves its e-mail address shown */
  private static final String                 ANN_SHOWN  = "2001";

  /** Hid its e-mail address */
  private static final String                 BEN_HIDDEN = "2002";

  /** Indexed before the document held the {@code emailShown} field */
  private static final String                 CAT_LEGACY = "2003";

  private static final long                   EMAIL_SETTING_ID = 7L;

  private static final ObjectMapper           MAPPER     = new ObjectMapper();

  private static ProfileSearchConnector       searchConnector;

  private static ProfileSearchConnector       existingIndexSearchConnector;

  private static ProfilePropertySetting       emailSetting;

  @BeforeClass
  public static void indexProfiles() throws Exception {
    ProfilePropertyService profilePropertyService = mock(ProfilePropertyService.class);
    when(profilePropertyService.getPropertySettings()).thenReturn(Collections.emptyList());
    emailSetting = new ProfilePropertySetting();
    emailSetting.setId(EMAIL_SETTING_ID);
    emailSetting.setPropertyName(Profile.EMAIL);
    emailSetting.setActive(true);
    emailSetting.setVisible(true);
    when(profilePropertyService.getProfileSettingByName(Profile.EMAIL)).thenReturn(emailSetting);
    when(profilePropertyService.getHiddenProfilePropertyIds(Long.parseLong(BEN_HIDDEN))).thenReturn(List.of(EMAIL_SETTING_ID));
    IdentityManager identityManager = mock(IdentityManager.class);
    UserPermissionService userPermissionService = mock(UserPermissionService.class);
    when(userPermissionService.getPermissionTokens(anyString())).thenReturn(Collections.emptyList());

    Map<String, Identity> identities = Map.of(ALICE_INT, identity(ALICE_INT, "alice.int", false, null, null),
                                              BOB_EXT, identity(BOB_EXT, "bob.ext", true, null, null),
                                              CAROL_EXT, identity(CAROL_EXT, "carol.ext", true, NOW - 3600000L, null),
                                              DAVE_EXT, identity(DAVE_EXT, "dave.ext", true, null, NOW - 7200000L),
                                              ERIN_INT, identity(ERIN_INT, "erin.int", false, NOW - 86400000L, NOW - 3600000L),
                                              ANN_SHOWN, emailIdentity(ANN_SHOWN, "ann", "shownmail"),
                                              BEN_HIDDEN, emailIdentity(BEN_HIDDEN, "ben", "hiddenmail"),
                                              CAT_LEGACY, emailIdentity(CAT_LEGACY, "cat", "legacymail"));
    identities.forEach((id, identity) -> when(identityManager.getIdentity(id)).thenReturn(identity));

    InitParams indexingParams = new InitParams();
    PropertiesParam indexingProperties = new PropertiesParam();
    indexingProperties.setName("constructor.params");
    indexingProperties.setProperty("index_alias", INDEX);
    indexingProperties.setProperty("index_current", INDEX);
    indexingParams.addParam(indexingProperties);
    ProfileIndexingServiceConnector indexingConnector = new ProfileIndexingServiceConnector(indexingParams,
                                                                                            identityManager,
                                                                                            mock(IdentityDAO.class),
                                                                                            mock(ConnectionDAO.class),
                                                                                            profilePropertyService,
                                                                                            mock(TranslationService.class),
                                                                                            mock(UserACL.class),
                                                                                            userPermissionService);

    send("PUT", "/" + INDEX, "{\"settings\": " + indexSettings() + ", \"mappings\": " + indexingConnector.getMapping() + "}");
    send("PUT",
         "/" + EXISTING_INDEX,
         "{\"settings\": " + indexSettings() + ", \"mappings\": " + mappingWithoutEmailShown(indexingConnector) + "}");
    for (String id : identities.keySet()) {
      String document = indexingConnector.create(id).toJSON();
      if (CAT_LEGACY.equals(id)) {
        ObjectNode legacyDocument = (ObjectNode) MAPPER.readTree(document);
        legacyDocument.remove(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD);
        document = MAPPER.writeValueAsString(legacyDocument);
      }
      send("PUT", "/" + INDEX + "/_doc/" + id + "?refresh=wait_for", document);
      send("PUT", "/" + EXISTING_INDEX + "/_doc/" + id + "?refresh=wait_for", document);
    }

    searchConnector = searchConnector(INDEX, profilePropertyService, userPermissionService);
    existingIndexSearchConnector = searchConnector(EXISTING_INDEX, profilePropertyService, userPermissionService);
  }

  @AfterClass
  public static void deleteIndex() throws Exception {
    send("DELETE", "/" + INDEX, null);
    send("DELETE", "/" + EXISTING_INDEX, null);
  }

  /**
   * Not enrolled and never connected, the Creation tab's filter: not invited,
   * never signed in, an External account included
   */
  @Test
  public void testNotEnrolledNeverConnectedListsExternalAccounts() {
    assertListed(filter("notEnrolled", false), ALICE_INT, BOB_EXT);
  }

  /**
   * Enrolled and never connected, the Invitations tab's filter: invited, never
   * signed in, an External account included
   */
  @Test
  public void testEnrolledNeverConnectedListsExternalAccounts() {
    assertListed(filter("enrolled", false), CAROL_EXT);
  }

  /**
   * No enrollment possible: signed in without an invitation, and no other
   * External account
   */
  @Test
  public void testNoEnrollmentPossibleAddsNoExternalAccount() {
    assertListed(filter("noEnrollmentPossible", null), DAVE_EXT);
  }

  /**
   * The document records the owner's choice on the real mapping: the address
   * of a profile that leaves it shown holds {@code true}, the address of one
   * that hid it {@code false}, and a document indexed before the field existed
   * holds none
   */
  @Test
  public void testIndexedDocumentsRecordWhetherTheEmailAddressIsShown() throws Exception {
    assertEquals(List.of(ANN_SHOWN), emailShownIds("true"));
    assertEquals(List.of(BEN_HIDDEN), emailShownIds("false"));
    assertEquals(List.of(CAT_LEGACY), emailShownIds(null));
  }

  /**
   * An administrator's search matches every address: shown, hidden, and the
   * one of a profile not reindexed yet, as the name search and as the e-mail
   * criterion of the advanced filter
   */
  @Test
  public void testAdministratorFindsEveryEmailAddress() {
    for (boolean displayed : new boolean[] { true, false }) {
      withPlatformDisplayingEmail(displayed, () -> {
        assertListed(emailNameSearch("shownmail", true), ANN_SHOWN);
        assertListed(emailNameSearch("hiddenmail", true), BEN_HIDDEN);
        assertListed(emailNameSearch("legacymail", true), CAT_LEGACY);
        assertListed(emailNameSearch("hiddenmail@itemail.example", true), BEN_HIDDEN);
        assertListed(emailCriterion("shownmail", true), ANN_SHOWN);
        assertListed(emailCriterion("hiddenmail", true), BEN_HIDDEN);
        assertListed(emailCriterion("legacymail", true), CAT_LEGACY);
        assertListed(emailCriterion("hidden mail", true), BEN_HIDDEN);
      });
    }
  }

  /**
   * Any other viewer's search matches the addresses shown to them: not the
   * one its owner hid, nor the one of a profile whose document does not say
   * it is shown
   */
  @Test
  public void testOtherViewerFindsTheShownEmailAddressesOnly() {
    assertListed(emailNameSearch("shownmail", false), ANN_SHOWN);
    assertListed(emailNameSearch("shownmail@itemail.example", false), ANN_SHOWN);
    assertListed(emailNameSearch("hiddenmail", false));
    assertListed(emailNameSearch("hiddenmail@itemail.example", false));
    assertListed(emailNameSearch("legacymail", false));
    assertListed(emailCriterion("shownmail", false), ANN_SHOWN);
    assertListed(emailCriterion("hiddenmail", false));
    assertListed(emailCriterion("legacymail", false));
    assertListed(emailCriterion("shown mail", false), ANN_SHOWN);
    assertListed(emailCriterion("hidden mail", false));
    assertListed(emailCriterion("itemail.example", false), ANN_SHOWN);
  }

  /**
   * While the platform displays no address, because the e-mail property is
   * not active or not visible, any other viewer finds none by e-mail, the name
   * search keeping its other branches
   */
  @Test
  public void testOtherViewerFindsNoEmailAddressWhilePlatformDisplaysNone() {
    for (boolean[] displayed : new boolean[][] { { false, true }, { true, false } }) {
      withPlatformDisplayingEmail(displayed[0], displayed[1], () -> {
        assertListed(emailNameSearch("shownmail", false));
        assertListed(emailCriterion("shownmail", false));
        assertListed(emailCriterion("itemail.example", false));
        // the name branch still matches
        assertListed(emailNameSearch("itemail", false), ANN_SHOWN, BEN_HIDDEN, CAT_LEGACY);
      });
    }
    assertListed(emailNameSearch("shownmail", false), ANN_SHOWN);
  }

  /**
   * An index the platform created before the {@code emailShown} field existed
   * has no mapping for it: Elasticsearch maps it, once the profiles are
   * indexed again, as it does any string, with the mapping's dynamic template.
   * The viewers' searches answer on that index as on a new one.
   */
  @Test
  public void testIndexCreatedBeforeTheFieldExistedAnswersEveryViewer() throws Exception {
    assertEquals("text",
                 MAPPER.readTree(send("GET", "/" + EXISTING_INDEX + "/_mapping", null))
                       .get(EXISTING_INDEX)
                       .get("mappings")
                       .get("properties")
                       .get(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD)
                       .get("type")
                       .asString());

    assertListed(existingIndexSearchConnector, emailNameSearch("shownmail", true), ANN_SHOWN);
    assertListed(existingIndexSearchConnector, emailNameSearch("hiddenmail", true), BEN_HIDDEN);
    assertListed(existingIndexSearchConnector, emailNameSearch("legacymail", true), CAT_LEGACY);
    assertListed(existingIndexSearchConnector, emailCriterion("hiddenmail", true), BEN_HIDDEN);

    assertListed(existingIndexSearchConnector, emailNameSearch("shownmail", false), ANN_SHOWN);
    assertListed(existingIndexSearchConnector, emailNameSearch("hiddenmail", false));
    assertListed(existingIndexSearchConnector, emailNameSearch("legacymail", false));
    assertListed(existingIndexSearchConnector, emailCriterion("shownmail", false), ANN_SHOWN);
    assertListed(existingIndexSearchConnector, emailCriterion("hiddenmail", false));
    assertListed(existingIndexSearchConnector, emailCriterion("itemail.example", false), ANN_SHOWN);
  }

  private static ProfileSearchConnector searchConnector(String index,
                                                        ProfilePropertyService profilePropertyService,
                                                        UserPermissionService userPermissionService) {
    InitParams searchParams = new InitParams();
    PropertiesParam searchProperties = new PropertiesParam();
    searchProperties.setName("constructor.params");
    searchProperties.setProperty("index", index);
    searchParams.addParam(searchProperties);
    return new ProfileSearchConnector(searchParams,
                                      new ElasticSearchingClient(new ElasticIndexingAuditTrail()),
                                      profilePropertyService,
                                      userPermissionService);
  }

  private static String mappingWithoutEmailShown(ProfileIndexingServiceConnector indexingConnector) {
    ObjectNode mapping = (ObjectNode) MAPPER.readTree(indexingConnector.getMapping());
    ObjectNode properties = (ObjectNode) mapping.get("properties");
    assertTrue(properties.has(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD));
    properties.remove(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD);
    return MAPPER.writeValueAsString(mapping);
  }

  private static List<String> emailShownIds(String value) throws Exception {
    String idsClause = "{\"ids\": {\"values\": [\"" + ANN_SHOWN + "\", \"" + BEN_HIDDEN + "\", \"" + CAT_LEGACY + "\"]}}";
    String body = value == null ?
                               "{\"query\": {\"bool\": {\"must_not\": {\"exists\": {\"field\": \"emailShown\"}}, \"filter\": " + idsClause
                                   + "}}}" :
                               "{\"query\": {\"bool\": {\"filter\": [{\"term\": {\"emailShown\": \"" + value + "\"}}, " + idsClause
                                   + "]}}}";
    List<String> ids = new ArrayList<>();
    for (JsonNode hit : MAPPER.readTree(send("POST", "/" + INDEX + "/_search", body)).get("hits").get("hits")) {
      ids.add(hit.get("_id").asString());
    }
    return ids.stream().sorted().toList();
  }

  private static ProfileFilter emailNameSearch(String name, boolean everyAddress) {
    ProfileFilter filter = new ProfileFilter();
    filter.setName(name);
    filter.setSearchEmail(true);
    filter.setSearchHiddenEmail(everyAddress);
    return filter;
  }

  private static ProfileFilter emailCriterion(String value, boolean everyAddress) {
    ProfileFilter filter = new ProfileFilter();
    filter.setSearchHiddenEmail(everyAddress);
    filter.setProfileSettings(Map.of(Profile.EMAIL, value));
    return filter;
  }

  private static void withPlatformDisplayingEmail(boolean displayed, Runnable assertions) {
    withPlatformDisplayingEmail(displayed, displayed, assertions);
  }

  private static void withPlatformDisplayingEmail(boolean active, boolean visible, Runnable assertions) {
    emailSetting.setActive(active);
    emailSetting.setVisible(visible);
    try {
      assertions.run();
    } finally {
      emailSetting.setActive(true);
      emailSetting.setVisible(true);
    }
  }

  private static void assertListed(ProfileFilter filter, String... expectedIds) {
    assertListed(searchConnector, filter, expectedIds);
  }

  private static void assertListed(ProfileSearchConnector connector, ProfileFilter filter, String... expectedIds) {
    List<String> listed = connector.search(null, filter, null, 0, 20);
    assertEquals(List.of(expectedIds).stream().sorted().toList(), listed.stream().sorted().toList());
    assertEquals(expectedIds.length, connector.count(null, filter, null));
  }

  /**
   * The filter the users list builds from {@code enrollmentStatus} and
   * {@code isConnected}, with a name searched, as when the administrator types
   * one in the users table: the list then answers through Elasticsearch
   */
  private static ProfileFilter filter(String enrollmentStatus, Boolean connected) {
    ProfileFilter filter = new ProfileFilter();
    filter.setName("itpending");
    filter.setEnrollmentStatus(enrollmentStatus);
    filter.setConnected(connected);
    return filter;
  }

  private static Identity identity(String id, String username, boolean external, Long enrollmentDate, Long lastLoginTime) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, username);
    identity.setId(id);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, "Itpending");
    profile.setProperty(Profile.LAST_NAME, username);
    profile.setProperty(Profile.EMAIL, username + "@example.com");
    if (external) {
      profile.setProperty(Profile.EXTERNAL, "true");
    }
    if (enrollmentDate != null) {
      profile.setProperty(Profile.ENROLLMENT_DATE, String.valueOf(enrollmentDate));
    }
    if (lastLoginTime != null) {
      profile.setProperty(Profile.LAST_LOGIN_TIME, String.valueOf(lastLoginTime));
    }
    identity.setProfile(profile);
    return identity;
  }

  /**
   * A profile whose name and user name never contain the word its address
   * does, so that only the e-mail branch of a search matches that word
   */
  private static Identity emailIdentity(String id, String firstName, String addressWord) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, "itemail." + firstName);
    identity.setId(id);
    Profile profile = new Profile(identity);
    profile.setProperty(Profile.FIRST_NAME, "Itemail");
    profile.setProperty(Profile.LAST_NAME, firstName);
    profile.setProperty(Profile.EMAIL, addressWord + "@itemail.example");
    identity.setProfile(profile);
    return identity;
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

  private static String send(String method, String path, String body) throws IOException, InterruptedException {
    HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(ES_URL + path)).header("Content-Type", "application/json");
    request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
    HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    assertTrue(method + " " + path + " answered " + response.statusCode() + ": " + response.body(),
               response.statusCode() < 300);
    return response.body();
  }
}
