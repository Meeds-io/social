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
package org.exoplatform.social.service.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.security.Principal;
import java.util.List;
import java.util.Map;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.SecurityContext;
import javax.ws.rs.core.UriInfo;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.commons.utils.TimeConvertUtils;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.RelationshipManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.suggest.PeopleRestServices;
import org.exoplatform.social.service.rest.api.models.PeopleInfo;

/**
 * The position a user hid is given to that user and to the administrators only
 * by the people answers: the people information, the connections and the
 * suggestions.
 */
@RunWith(MockitoJUnitRunner.Silent.class)
public class PeopleRestHiddenPositionTest {

  private static final long      OWNER_IDENTITY_ID = 7L;

  private static final String    OWNER             = "alice";

  private static final String    POSITION          = "Solution Architect";

  @Mock
  private ProfilePropertyService profilePropertyService;

  @Mock
  private UserACL                userACL;

  @Mock
  private IdentityManager        identityManager;

  @Mock
  private RelationshipManager    relationshipManager;

  private Identity               ownerIdentity;

  private MockedStatic<Util>     utilStatic;

  private MockedStatic<TimeConvertUtils> timeConvertStatic;

  @Before
  public void setUp() throws Exception {
    ownerIdentity = identity(OWNER, String.valueOf(OWNER_IDENTITY_ID));
    ownerIdentity.getProfile().setProperty(Profile.POSITION, POSITION);

    ProfilePropertySetting positionSetting = new ProfilePropertySetting();
    positionSetting.setId(1L);
    positionSetting.setPropertyName(Profile.POSITION);
    positionSetting.setVisible(true);
    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(positionSetting);
    setStaticField("profilePropertyService", profilePropertyService);
    setStaticField("userACL", userACL);
    when(userACL.getSuperUser()).thenReturn("root");
    // every container lookup of Util answers its default value
    utilStatic = mockStatic(Util.class);
    utilStatic.when(() -> Util.getMediaType(anyString(), any(String[].class))).thenReturn(MediaType.APPLICATION_JSON_TYPE);
    utilStatic.when(() -> Util.getResponse(any(), any(), any(), any()))
              .thenAnswer(invocation -> Response.ok((Object) invocation.getArgument(0)).build());
    timeConvertStatic = mockStatic(TimeConvertUtils.class);
  }

  @After
  public void tearDown() throws Exception {
    setStaticField("profilePropertyService", null);
    setStaticField("userACL", null);
    ConversationState.setCurrent(null);
    utilStatic.close();
    timeConvertStatic.close();
  }

  @Test
  public void testPeopleInfoGivesAHiddenPositionToItsOwnerAndAdministratorsOnly() throws Exception {
    signIn("bob", false);
    assertEquals(null, peopleInfoPosition("bob"));
    signIn(OWNER, false);
    assertEquals(POSITION, peopleInfoPosition(OWNER));
    signIn("root", true);
    assertEquals(POSITION, peopleInfoPosition("root"));
  }

  @Test
  public void testConnectionGivesAHiddenPositionToItsOwnerAndAdministratorsOnly() {
    signIn("bob", false);
    assertEquals("", connectionPosition());
    signIn(OWNER, false);
    assertEquals(POSITION, connectionPosition());
    signIn("root", true);
    assertEquals(POSITION, connectionPosition());
  }

  @Test
  public void testConnectionsAnswerIsNotStored() throws Exception {
    signIn("bob", false);
    Identity viewerIdentity = identity("bob", "8");
    utilStatic.when(() -> Util.getIdentityManager(any())).thenReturn(identityManager);
    utilStatic.when(Util::getViewerId).thenReturn("bob");
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "bob", true)).thenReturn(viewerIdentity);
    @SuppressWarnings("unchecked")
    ListAccess<Identity> connections = mock(ListAccess.class);
    when(connections.load(0, 10)).thenReturn(new Identity[0]);
    when(identityManager.getConnectionsWithListAccess(viewerIdentity)).thenReturn(connections);

    assertNotStored(new PeopleRestService().searchConnection(mock(UriInfo.class),
                                                             mock(SecurityContext.class),
                                                             "portal",
                                                             null,
                                                             0,
                                                             10,
                                                             "en",
                                                             "json"));
  }

  @Test
  public void testConnectionWithItsActivityGivesAHiddenPositionToItsOwnerAndAdministratorsOnly() {
    signIn("bob", false);
    assertEquals("", connectionWithActivityPosition());
    signIn(OWNER, false);
    assertEquals(POSITION, connectionWithActivityPosition());
    signIn("root", true);
    assertEquals(POSITION, connectionWithActivityPosition());
  }

  @Test
  public void testSuggestionGivesAHiddenPositionToItsOwnerAndAdministratorsOnly() throws Exception {
    signIn("bob", false);
    assertEquals("", suggestionPosition("bob"));
    signIn(OWNER, false);
    assertEquals(POSITION, suggestionPosition(OWNER));
    signIn("root", true);
    assertEquals(POSITION, suggestionPosition("root"));
  }

  @Test
  public void testShownPositionIsGivenToAnotherUser() throws Exception {
    when(profilePropertyService.isPropertyShown(OWNER_IDENTITY_ID, Profile.POSITION)).thenReturn(true);
    signIn("bob", false);
    assertEveryAnswerGivesThePosition("bob");
  }

  @Test
  public void testPositionWithNoSettingIsGivenToAnotherUser() throws Exception {
    when(profilePropertyService.getProfileSettingByName(Profile.POSITION)).thenReturn(null);
    signIn("bob", false);
    assertEveryAnswerGivesThePosition("bob");
  }

  @Test
  public void testHiddenPositionIsNotGivenWithoutASession() {
    assertEquals(null, EntityBuilder.getPositionForCurrentUser(ownerIdentity));
  }

  private void assertEveryAnswerGivesThePosition(String viewer) throws Exception {
    assertEquals(POSITION, peopleInfoPosition(viewer));
    assertEquals(POSITION, connectionPosition());
    assertEquals(POSITION, connectionWithActivityPosition());
    assertEquals(POSITION, suggestionPosition(viewer));
  }

  private String peopleInfoPosition(String viewer) throws Exception {
    PeopleRestService peopleRestService = new PeopleRestService();
    Field identityManagerField = PeopleRestService.class.getDeclaredField("identityManager");
    identityManagerField.setAccessible(true); // NOSONAR
    identityManagerField.set(peopleRestService, identityManager);
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, OWNER)).thenReturn(ownerIdentity);
    Identity viewerIdentity = OWNER.equals(viewer) ? ownerIdentity : identity(viewer, "8");
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, viewer)).thenReturn(viewerIdentity);

    Response response = peopleRestService.getPeopleInfo(mock(UriInfo.class),
                                                        mock(SecurityContext.class),
                                                        OWNER,
                                                        "json",
                                                        null);
    assertNotStored(response);
    return ((PeopleInfo) response.getEntity()).getPosition();
  }

  private static void assertNotStored(Response response) {
    CacheControl cacheControl = (CacheControl) response.getMetadata().getFirst(HttpHeaders.CACHE_CONTROL);
    assertTrue(cacheControl.isPrivate());
    assertTrue(cacheControl.isNoStore());
  }

  private Object connectionPosition() {
    return new PeopleRestService.ConnectionInfoRestOut(ownerIdentity).get("position");
  }

  private Object connectionWithActivityPosition() {
    return new PeopleRestService.ConnectionInfoRestOut(ownerIdentity, mock(ExoSocialActivity.class), "en").get("position");
  }

  private String suggestionPosition(String viewer) throws Exception {
    Identity viewerIdentity = identity(viewer, "8");
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, viewer, false)).thenReturn(viewerIdentity);
    @SuppressWarnings("unchecked")
    ListAccess<Identity> connections = mock(ListAccess.class);
    when(connections.getSize()).thenReturn(1);
    when(relationshipManager.getConnections(viewerIdentity)).thenReturn(connections);
    when(relationshipManager.getSuggestions(viewerIdentity, 20, 50, 10)).thenReturn(Map.of(ownerIdentity, 3));
    when(identityManager.getLastIdentities(org.mockito.ArgumentMatchers.anyInt())).thenReturn(List.of());
    SecurityContext securityContext = mock(SecurityContext.class);
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(viewer);
    when(securityContext.getUserPrincipal()).thenReturn(principal);

    Response response = new PeopleRestServices(userACL, identityManager, relationshipManager).getSuggestions(securityContext,
                                                                                                           mock(UriInfo.class));
    return new JSONObject((String) response.getEntity()).getJSONArray("items").getJSONObject(0).getString("title");
  }

  private static Identity identity(String remoteId, String id) {
    Identity identity = new Identity(OrganizationIdentityProvider.NAME, remoteId);
    identity.setId(id);
    return identity;
  }

  private void signIn(String user, boolean administrator) {
    org.exoplatform.services.security.Identity viewer = new org.exoplatform.services.security.Identity(user);
    ConversationState.setCurrent(new ConversationState(viewer));
    when(userACL.isAdministrator(viewer)).thenReturn(administrator);
  }

  private void setStaticField(String name, Object value) throws Exception {
    Field field = EntityBuilder.class.getDeclaredField(name);
    field.setAccessible(true); // NOSONAR
    field.set(null, value);
  }

}
