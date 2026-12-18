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
package io.meeds.social.people.service;

import static io.meeds.social.people.service.PeopleDirectoryService.GROUP_FILTER_INVALID_MESSAGE;
import static io.meeds.social.people.service.PeopleDirectoryService.GROUP_NOT_SELECTABLE_MESSAGE;
import static io.meeds.social.people.service.PeopleDirectoryService.TOO_MANY_GROUPS_MESSAGE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.commons.utils.ListAccessImpl;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.UserPortalConfigService;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.GroupHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileSearchConnector;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.RelationshipManager;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.identity.permission.service.UserPermissionService;
import io.meeds.social.people.model.PeopleDirectoryEditorGroups;
import io.meeds.social.people.model.PeopleDirectoryGroup;
import io.meeds.social.translation.service.TranslationService;

/**
 * The group filter of a People Directory instance (EXO-93257): who may set
 * it, which groups each editor can select, how a save merges with the stored
 * groups, its fail-closed read and the users listed. A JUnit 4 class
 * registered in NoContainerTestSuite.
 */
@RunWith(MockitoJUnitRunner.class)
public class PeopleDirectoryGroupFilterServiceTest {

  private static final String  MANAGER       = "mary";

  private static final String  ADMIN         = "root";

  private static final String  EDITOR        = "john";

  private static final String  EXTERNAL      = "guest";

  private static final String  MANAGER_TYPE  = "manager";

  private static final String  WINDOW_ID     = "42";

  private static final SiteKey SITE_KEY      = SiteKey.portal("dw");

  private static final PageKey PAGE_KEY      = new PageKey(SITE_KEY, "people");

  private static final String  PARIS         = "/spaces/paris";

  private static final String  LYON          = "/spaces/lyon";

  private static final String  HR            = "/organization/hr";

  private static final String  ADMIN_GROUP   = "/platform/x";

  private static final String  GONE          = "/organization/gone";

  @Mock
  private UserACL                 userAcl;

  @Mock
  private LayoutService           layoutService;

  @Mock
  private UserPortalConfigService userPortalConfigService;

  @Mock
  private ProfilePropertyService  profilePropertyService;

  @Mock
  private TranslationService      translationService;

  @Mock
  private IdentityManager         identityManager;

  @Mock
  private RelationshipManager     relationshipManager;

  @Mock
  private ProfileSearchConnector  profileSearchConnector;

  @Mock
  private UserPermissionService   userPermissionService;

  @Mock
  private OrganizationService     organizationService;

  @Mock
  private SpaceService            spaceService;

  @Mock
  private GroupHandler            groupHandler;

  @Mock
  private ListAccess<org.exoplatform.social.core.identity.model.Identity> users;

  @InjectMocks
  private PeopleDirectoryService  peopleDirectoryService;

  private final Map<String, Identity> identities = new HashMap<>();

  /** The space display names by group, as the space search reads them. */
  private final Map<String, String>   spaceNames = new LinkedHashMap<>();

  private Page                    page;

  @Before
  public void setUp() throws Exception {
    lenient().when(userAcl.getAdminMSType()).thenReturn(MANAGER_TYPE);
    for (String username : List.of(MANAGER, ADMIN, EDITOR)) {
      Identity identity = mock(Identity.class);
      identities.put(username, identity);
      lenient().when(userAcl.getUserIdentity(username)).thenReturn(identity);
      lenient().when(userAcl.isAdministrator(identity)).thenReturn(ADMIN.equals(username));
    }
    lenient().when(userPermissionService.getPermissionTokens(anyString())).thenReturn(List.of());
    // a manager of Paris and HR, a member of Lyon, an inherited manager of Lyon
    lenient().when(userPermissionService.getPermissionTokens(MANAGER))
             .thenReturn(List.of(MANAGER_TYPE + ":" + PARIS,
                                 "*:" + HR,
                                 "member:" + LYON,
                                 UserPermissionService.INHERITED_TOKEN_PREFIX + MANAGER_TYPE + ":" + LYON));
    lenient().when(organizationService.getGroupHandler()).thenReturn(groupHandler);
    group(PARIS, "paris", "Paris office");
    group(LYON, "lyon", "Lyon office");
    group(HR, "hr", "Human resources");
    group(ADMIN_GROUP, "x", "Board");
    lenient().when(spaceService.getSpaceGroupIdsByDisplayName(anyString(), anyInt()))
             .thenAnswer(invocation -> spaceNames.entrySet()
                                                 .stream()
                                                 .filter(entry -> StringUtils.containsIgnoreCase(entry.getValue(),
                                                                                                 invocation.getArgument(0)))
                                                 .map(Map.Entry::getKey)
                                                 .limit(invocation.<Integer> getArgument(1))
                                                 .toList());
    space(PARIS, "3", "Paris office");
    space(LYON, "4", "Lyon office");
    page = pageHolding(WINDOW_ID);
    lenient().when(layoutService.getPage(PAGE_KEY)).thenReturn(page);
  }

  @Test
  public void canSetGroupFilterHoldsForAnAdministratorOrADirectManagerOnly() {
    assertTrue(peopleDirectoryService.canSetGroupFilter(ADMIN));
    assertTrue(peopleDirectoryService.canSetGroupFilter(MANAGER));
    assertFalse(peopleDirectoryService.canSetGroupFilter(EDITOR));
    assertFalse(peopleDirectoryService.canSetGroupFilter(null));
    assertFalse(peopleDirectoryService.canSetGroupFilter("unknown"));
  }

  @Test
  public void managedGroupsAreTheDirectManagerAndStarMembershipsOnly() {
    // member of Lyon and an inherited manager of Lyon: not a manager of Lyon
    assertEquals(Set.of(PARIS, HR), peopleDirectoryService.getManagedGroupIds(MANAGER));

    when(userPermissionService.getPermissionTokens(EDITOR))
      .thenReturn(List.of(UserPermissionService.INHERITED_TOKEN_PREFIX + "*:" + HR, "member:" + PARIS, "malformed"));
    assertEquals(Set.of(), peopleDirectoryService.getManagedGroupIds(EDITOR));
    assertFalse(peopleDirectoryService.canSetGroupFilter(EDITOR));
  }

  @Test
  public void normalizeGroupFilterKeepsTheStoredValueForAnEditorWhoMayNotSetIt() {
    String stored = stored(ADMIN_GROUP, null);

    assertEquals(stored, peopleDirectoryService.normalizeGroupFilter("[]", stored, EDITOR));
    assertEquals(stored, peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]", stored, EDITOR));
    assertEquals("[]", peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]", null, EDITOR));
  }

  @Test
  public void normalizeGroupFilterKeepsTheGroupsAManagerCannotSelectAndReplacesTheOthers() {
    String stored = "[" + entry(ADMIN_GROUP, null) + "," + entry(PARIS, "3") + "]";

    JSONArray groups = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + HR + "\"]", stored, MANAGER));

    assertEquals(2, groups.length());
    assertEquals(ADMIN_GROUP, groups.getJSONObject(0).getString("groupId"));
    assertEquals(HR, groups.getJSONObject(1).getString("groupId"));
    assertTrue(groups.getJSONObject(1).isNull("spaceId"));
  }

  @Test
  public void normalizeGroupFilterStoresASpaceGroupWithTheIdOfItsSpace() {
    JSONArray groups = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\",\"" + PARIS + "\"]",
                                                                                 null,
                                                                                 MANAGER));

    assertEquals(1, groups.length());
    assertEquals(PARIS, groups.getJSONObject(0).getString("groupId"));
    assertEquals("3", groups.getJSONObject(0).getString("spaceId"));
  }

  @Test
  public void normalizeGroupFilterStoresARecreatedSpaceGroupWithItsNewSpace() {
    // the space was deleted then re-created under the same name: id 99 is gone
    JSONArray groups = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]",
                                                                                 stored(PARIS, "99"),
                                                                                 MANAGER));

    assertEquals(1, groups.length());
    assertEquals(PARIS, groups.getJSONObject(0).getString("groupId"));
    assertEquals("3", groups.getJSONObject(0).getString("spaceId"));
    assertEquals(List.of(PARIS), peopleDirectoryService.getGroupFilter(groups.toString(), null));
  }

  @Test
  public void normalizeGroupFilterRefusesAGroupTheEditorCannotSelect() {
    // a group the manager is a member of, an inherited manager of, or not in
    for (String groupId : List.of(LYON, ADMIN_GROUP, GONE)) {
      IllegalArgumentException e = assertThrows(groupId,
                                                IllegalArgumentException.class,
                                                () -> peopleDirectoryService.normalizeGroupFilter("[\"" + groupId + "\"]",
                                                                                                  null,
                                                                                                  MANAGER));
      assertEquals(groupId, GROUP_NOT_SELECTABLE_MESSAGE, e.getMessage());
    }
    // an administrator selects any group that exists
    assertEquals(1, new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + LYON + "\"]", null, ADMIN)).length());
    assertEquals(GROUP_NOT_SELECTABLE_MESSAGE,
                 assertThrows(IllegalArgumentException.class,
                              () -> peopleDirectoryService.normalizeGroupFilter("[\"" + GONE + "\"]", null, ADMIN)).getMessage());
  }

  @Test
  public void normalizeGroupFilterKeepsTheOtherLiveGroupsAndDropsTheVanishedOnes() {
    String stored = "[" + entry(ADMIN_GROUP, null) + "," + entry(GONE, null) + "," + entry(PARIS, "3") + "]";

    JSONArray off = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[]", stored, MANAGER));
    assertEquals(1, off.length());
    assertEquals(ADMIN_GROUP, off.getJSONObject(0).getString("groupId"));

    // ON with other groups, the vanished group is dropped too, so that the
    // directory no longer counts as missing groups
    JSONArray on = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]", stored, MANAGER));
    assertEquals(List.of(ADMIN_GROUP, PARIS),
                 IntStream.range(0, on.length()).mapToObj(i -> on.getJSONObject(i).getString("groupId")).toList());
    PeopleDirectoryEditorGroups saved = peopleDirectoryService.getEditorGroups(on.toString(), null, MANAGER);
    assertFalse(saved.unresolvableGroups());
    assertFalse(saved.missingGroups());

    // an administrator turning it OFF drops every group
    assertEquals("[]", peopleDirectoryService.normalizeGroupFilter("[]", stored, ADMIN));
  }

  @Test
  public void normalizeGroupFilterRefusesTheSaveWhenAStoredGroupCannotBeLookedUp() throws Exception {
    String stored = "[" + entry(ADMIN_GROUP, null) + "," + entry(PARIS, "3") + "]";
    // the store fails while the editor saves: the group the editor cannot
    // select is not proven gone, and must not be dropped
    when(groupHandler.findGroupById(ADMIN_GROUP)).thenThrow(new IllegalStateException("store down"));

    for (String posted : List.of("[]", "[\"" + PARIS + "\"]")) {
      assertThrows(posted,
                   IllegalStateException.class,
                   () -> peopleDirectoryService.normalizeGroupFilter(posted, stored, MANAGER));
    }
  }

  @Test
  public void editorGroupsNeverShowAnExistingGroupAsMissingOnAStoreFailure() throws Exception {
    String stored = "[" + entry(ADMIN_GROUP, null) + "]";
    Group board = groupHandler.findGroupById(ADMIN_GROUP);
    // the store fails once, before or after answering: the read fails, or
    // shows the group as a chip, never as missing
    for (boolean failFirst : List.of(true, false)) {
      if (failFirst) {
        doThrow(new IllegalStateException("store down")).doReturn(board).when(groupHandler).findGroupById(ADMIN_GROUP);
      } else {
        doReturn(board).doThrow(new IllegalStateException("store down")).when(groupHandler).findGroupById(ADMIN_GROUP);
      }
      try {
        PeopleDirectoryEditorGroups admin = peopleDirectoryService.getEditorGroups(stored, null, ADMIN);
        assertFalse("failFirst=" + failFirst, admin.missingGroups());
        assertEquals("failFirst=" + failFirst, List.of(new PeopleDirectoryGroup(ADMIN_GROUP, "Board")), admin.groups());
      } catch (IllegalStateException e) {
        // refused: the drawer gets no group filter to post
      }
    }
  }

  @Test
  public void normalizeGroupFilterNeverDropsAnExistingGroupOnAPassingStoreFailure() throws Exception {
    String stored = "[" + entry(ADMIN_GROUP, null) + "]";
    Group board = groupHandler.findGroupById(ADMIN_GROUP);
    // the store fails once, before or after answering: the save is refused,
    // or keeps the group, never stores the filter without it
    for (boolean failFirst : List.of(true, false)) {
      if (failFirst) {
        doThrow(new IllegalStateException("store down")).doReturn(board).when(groupHandler).findGroupById(ADMIN_GROUP);
      } else {
        doReturn(board).doThrow(new IllegalStateException("store down")).when(groupHandler).findGroupById(ADMIN_GROUP);
      }
      try {
        String saved = peopleDirectoryService.normalizeGroupFilter("[]", stored, MANAGER);
        assertEquals("failFirst=" + failFirst, ADMIN_GROUP, new JSONArray(saved).getJSONObject(0).getString("groupId"));
      } catch (IllegalStateException e) {
        // refused: nothing is stored
      }
    }
    // an administrator selects every live group, so keeps none of the stored
    // ones and looks none up: a store failure cannot refuse turning the
    // filter OFF
    clearInvocations(groupHandler);
    assertEquals("[]", peopleDirectoryService.normalizeGroupFilter("[]", stored, ADMIN));
    verify(groupHandler, never()).findGroupById(ADMIN_GROUP);
  }

  @Test
  public void normalizeGroupFilterRefusesTheInvalidForms() {
    for (String value : List.of("not json", "{}", "[1]", "[\"\"]", "[null]", "[{\"groupId\":\"" + PARIS + "\"}]")) {
      IllegalArgumentException e = assertThrows(value,
                                                IllegalArgumentException.class,
                                                () -> peopleDirectoryService.normalizeGroupFilter(value, null, MANAGER));
      assertEquals(value, GROUP_FILTER_INVALID_MESSAGE, e.getMessage());
    }
  }

  @Test
  public void normalizeGroupFilterRefusesMoreThanTwentyLiveGroups() throws Exception {
    List<String> groupIds = IntStream.range(0, 21).mapToObj(i -> "/organization/g" + i).toList();
    for (String groupId : groupIds) {
      group(groupId, groupId.substring(14), groupId);
    }
    String posted = groupIds.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(",", "[", "]"));
    assertEquals(TOO_MANY_GROUPS_MESSAGE,
                 assertThrows(IllegalArgumentException.class,
                              () -> peopleDirectoryService.normalizeGroupFilter(posted, null, ADMIN)).getMessage());

    // 20 posted plus a live group the manager cannot select: 21 applied
    when(userPermissionService.getPermissionTokens(MANAGER))
      .thenReturn(groupIds.subList(0, 20).stream().map(id -> MANAGER_TYPE + ":" + id).toList());
    String twenty = groupIds.subList(0, 20).stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(",", "[", "]"));
    assertEquals(TOO_MANY_GROUPS_MESSAGE,
                 assertThrows(IllegalArgumentException.class,
                              () -> peopleDirectoryService.normalizeGroupFilter(twenty,
                                                                                stored(ADMIN_GROUP, null),
                                                                                MANAGER)).getMessage());
    // a vanished group does not count, and is dropped
    assertEquals(20, new JSONArray(peopleDirectoryService.normalizeGroupFilter(twenty, stored(GONE, null), MANAGER)).length());
  }

  @Test
  public void groupFilterReadsTheLiveGroupsAndFailsClosed() {
    assertNull(peopleDirectoryService.getGroupFilter(null, null));
    assertNull(peopleDirectoryService.getGroupFilter("[]", null));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter("not json", null));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter("{\"groupId\":\"" + HR + "\"}", null));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter("[\"" + HR + "\"]", null));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter(stored(GONE, null), null));
    // a space deleted then re-created under the same name: a new space id
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter(stored(PARIS, "99"), null));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter(stored(PARIS, null), null));
    assertEquals(List.of(HR, PARIS),
                 peopleDirectoryService.getGroupFilter("[" + entry(HR, null) + "," + entry(GONE, null) + "," + entry(PARIS, "3")
                     + "]", null));
  }

  @Test
  public void editorGroupsShowTheSelectableGroupsAndOnlyFlagTheOthers() {
    String stored = "[" + entry(ADMIN_GROUP, null) + "," + entry(PARIS, "3") + "," + entry(GONE, null) + "]";

    PeopleDirectoryEditorGroups manager = peopleDirectoryService.getEditorGroups(stored, null, MANAGER);
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office")), manager.groups());
    assertTrue(manager.otherGroupsApplied());
    assertEquals(1, manager.otherGroupsCount());
    assertTrue(manager.unresolvableGroups());
    assertTrue(manager.missingGroups());

    PeopleDirectoryEditorGroups editor = peopleDirectoryService.getEditorGroups(stored, null, EDITOR);
    assertEquals(List.of(), editor.groups());
    assertTrue(editor.otherGroupsApplied());
    // an editor who may not set the filter gets no count, nor the vanished groups
    assertEquals(0, editor.otherGroupsCount());
    assertFalse(editor.unresolvableGroups());
    // but is told that the directory misses groups, never which
    assertTrue(editor.missingGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(HR, null), null, MANAGER).unresolvableGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(HR, null), null, MANAGER).missingGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(HR, null), null, EDITOR).missingGroups());

    PeopleDirectoryEditorGroups admin = peopleDirectoryService.getEditorGroups(stored, null, ADMIN);
    assertEquals(List.of(new PeopleDirectoryGroup(ADMIN_GROUP, "Board"), new PeopleDirectoryGroup(PARIS, "Paris office")),
                 admin.groups());
    assertFalse(admin.otherGroupsApplied());
    assertEquals(0, admin.otherGroupsCount());

    // a vanished group is neither shown nor applied
    assertFalse(peopleDirectoryService.getEditorGroups(stored(GONE, null), null, EDITOR).otherGroupsApplied());
    assertFalse(peopleDirectoryService.getEditorGroups("[]", null, EDITOR).otherGroupsApplied());
  }

  @Test
  public void editorGroupsFlagAStoredValueTheDirectoryCannotReadSoThatTurningItOffClearsIt() {
    for (String invalid : List.of("not json", "{}", "[\"" + HR + "\"]")) {
      // the directory lists nobody: the drawer must show the filter as set
      assertEquals(invalid, List.of(), peopleDirectoryService.getGroupFilter(invalid, null));
      assertTrue(invalid, peopleDirectoryService.getEditorGroups(invalid, null, MANAGER).unresolvableGroups());
      assertTrue(invalid, peopleDirectoryService.getEditorGroups(invalid, null, ADMIN).unresolvableGroups());
      assertTrue(invalid, peopleDirectoryService.getEditorGroups(invalid, null, MANAGER).groupFilterInvalid());
      // an editor who may not set the filter cannot clear it either
      assertFalse(invalid, peopleDirectoryService.getEditorGroups(invalid, null, EDITOR).unresolvableGroups());
      assertFalse(invalid, peopleDirectoryService.getEditorGroups(invalid, null, EDITOR).groupFilterInvalid());
      // but is told that the directory misses groups
      assertTrue(invalid, peopleDirectoryService.getEditorGroups(invalid, null, EDITOR).missingGroups());
      assertTrue(invalid, peopleDirectoryService.getEditorGroups(invalid, null, MANAGER).missingGroups());
      // turning it OFF stores no group
      assertEquals(invalid, "[]", peopleDirectoryService.normalizeGroupFilter("[]", invalid, MANAGER));
    }
    // an array holding one invalid entry is not read either, its live groups still shown
    String mixed = "[" + entry(PARIS, "3") + ",1]";
    PeopleDirectoryEditorGroups manager = peopleDirectoryService.getEditorGroups(mixed, null, MANAGER);
    assertTrue(manager.unresolvableGroups());
    // so that Apply rewrites it with the shown groups unchanged
    assertTrue(manager.groupFilterInvalid());
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office")), manager.groups());
    JSONArray rewritten = new JSONArray(peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]", mixed, MANAGER));
    assertEquals(1, rewritten.length());
    assertEquals(PARIS, rewritten.getJSONObject(0).getString("groupId"));
    assertEquals(List.of(PARIS), peopleDirectoryService.getGroupFilter(rewritten.toString(), null));
    // a readable value is not flagged
    assertFalse(peopleDirectoryService.getEditorGroups(null, null, MANAGER).unresolvableGroups());
    assertFalse(peopleDirectoryService.getEditorGroups("[]", null, MANAGER).unresolvableGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(PARIS, "3"), null, MANAGER).unresolvableGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(PARIS, "3"), null, MANAGER).groupFilterInvalid());
    assertFalse(peopleDirectoryService.getEditorGroups(null, null, EDITOR).missingGroups());
    assertFalse(peopleDirectoryService.getEditorGroups("[]", null, EDITOR).missingGroups());
    // a vanished group is unresolvable, not invalid
    assertTrue(peopleDirectoryService.getEditorGroups(stored(GONE, null), null, MANAGER).unresolvableGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(stored(GONE, null), null, MANAGER).groupFilterInvalid());
  }

  @Test
  public void selectableGroupsOfAManagerAreTheManagedGroupsMatchingTheQuery() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(MANAGER))).thenReturn(true);

    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office"), new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, " ", null, MANAGER));
    assertEquals(List.of(new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "human", null, MANAGER));
    verify(groupHandler, never()).findGroupsByKeyword(anyString());
    verify(groupHandler, never()).getAllGroups();

    // the groups the drawer already holds are left out
    assertEquals(List.of(new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "", List.of(PARIS), MANAGER));
  }

  /**
   * A manager's search, as an administrator's, matches a group's own name, the
   * last segment of its id, never its parent groups' names (EXO-93257).
   */
  @Test
  public void selectableGroupsOfAManagerAreNotFoundByTheirParentGroupName() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(MANAGER))).thenReturn(true);
    String organization = "/organization";
    group(organization, "organization", "Organization");
    when(userPermissionService.getPermissionTokens(MANAGER)).thenReturn(List.of(MANAGER_TYPE + ":" + organization,
                                                                                 MANAGER_TYPE + ":" + HR));

    // the parent's name finds the parent, never its sub-groups
    assertEquals(List.of(new PeopleDirectoryGroup(organization, "Organization")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "organization", null, MANAGER));
    // a sub-group is found by its own name
    assertEquals(List.of(new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "hr", null, MANAGER));
  }

  @Test
  public void selectableGroupsOfAManagerMatchTheManagedSpacesOnTheirCurrentNameOnly() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(MANAGER))).thenReturn(true);

    // a space the manager does not manage is never offered, whatever its name
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "office", null, MANAGER));
    // a managed space renamed since is found by its current name
    space(PARIS, "3", "Harbour team");
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Harbour team")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "harbour", null, MANAGER));
    assertEquals(List.of(),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "office", null, MANAGER));
    // the platform-wide space name search is the administrator's only
    verify(spaceService, never()).getSpaceGroupIdsByDisplayName(anyString(), anyInt());
  }

  @Test
  public void selectableGroupsOfAnAdministratorLeaveOutTheHeldGroupsBeforeTheBound() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    List<String> groupIds = IntStream.range(0, 21).mapToObj(i -> "/organization/g" + i).toList();
    List<Group> groups = new ArrayList<>();
    for (String groupId : groupIds) {
      group(groupId, groupId.substring(14), groupId);
      groups.add(groupHandler.findGroupById(groupId));
    }
    searchable(groups);

    List<PeopleDirectoryGroup> selectable = peopleDirectoryService.getSelectableGroups(PAGE_KEY,
                                                                                       SITE_KEY,
                                                                                       WINDOW_ID,
                                                                                       "",
                                                                                       List.of(groupIds.getFirst()),
                                                                                       ADMIN);

    assertEquals(groupIds.subList(1, 21), selectable.stream().map(PeopleDirectoryGroup::groupId).toList());
    // at most MAX_GROUPS_SUGGESTED groups
    assertEquals(groupIds.subList(0, 20),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "", null, ADMIN)
                                       .stream()
                                       .map(PeopleDirectoryGroup::groupId)
                                       .toList());
  }

  @Test
  public void selectableGroupsOfAnAdministratorAreTheGroupsMatchingTheirNameTheirLabelOrTheirSpaceName() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    searchable(List.of(groupHandler.findGroupById(ADMIN_GROUP),
                       groupHandler.findGroupById(PARIS),
                       groupHandler.findGroupById(LYON),
                       groupHandler.findGroupById(HR)));

    // the name, ignoring case
    assertEquals(List.of(new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, " HR ", null, ADMIN));
    // the label, whatever the name, ignoring case
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office"), new PeopleDirectoryGroup(LYON, "Lyon office")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, " OFFICE ", null, ADMIN));
    assertEquals(List.of(new PeopleDirectoryGroup(ADMIN_GROUP, "Board")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "board", null, ADMIN));
    // never by its parent group, which the store does not match
    assertEquals(List.of(),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "/organization", null, ADMIN));
  }

  /**
   * The store ignores case itself on the shipped configuration, so the text is
   * searched once, as typed: a second search in lower case would read the
   * same matches again on each keystroke.
   */
  @Test
  public void selectableGroupsOfAnAdministratorSearchTheStoreOnceWithTheTypedText() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    searchable(List.of(groupHandler.findGroupById(HR)));

    assertEquals(List.of(new PeopleDirectoryGroup(HR, "Human resources")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "Hr", null, ADMIN));
    verify(groupHandler).findGroupsByKeyword("Hr");
    verify(groupHandler, never()).findGroupsByKeyword("hr");
  }

  /**
   * The administrator's search converts a bounded page of the store's search,
   * never every group of the platform: on a platform of some thousand groups,
   * reading them all took about 25 seconds a keystroke (EXO-93400).
   */
  @Test
  public void selectableGroupsOfAnAdministratorReadABoundedPageOfTheGroupSearch() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    List<Group> groups = new ArrayList<>();
    for (int i = 0; i < 300; i++) {
      String groupId = "/organization/team" + i;
      group(groupId, "team" + i, "Team " + i);
      groups.add(groupHandler.findGroupById(groupId));
    }
    @SuppressWarnings("unchecked")
    ListAccess<Group> found = mock(ListAccess.class);
    when(found.getSize()).thenReturn(groups.size());
    when(found.load(anyInt(), anyInt())).thenAnswer(invocation -> groups.subList(invocation.<Integer> getArgument(0),
                                                                                  invocation.<Integer> getArgument(0)
                                                                                      + invocation.<Integer> getArgument(1))
                                                                        .toArray(new Group[0]));
    when(groupHandler.findGroupsByKeyword("team")).thenReturn(found);

    List<PeopleDirectoryGroup> selectable = peopleDirectoryService.getSelectableGroups(PAGE_KEY,
                                                                                       SITE_KEY,
                                                                                       WINDOW_ID,
                                                                                       "team",
                                                                                       null,
                                                                                       ADMIN);

    assertEquals(IntStream.range(0, 20).mapToObj(i -> "/organization/team" + i).toList(),
                 selectable.stream().map(PeopleDirectoryGroup::groupId).toList());
    verify(found).load(0, PeopleDirectoryService.MAX_GROUPS + PeopleDirectoryService.MAX_GROUPS_SUGGESTED);
    verify(groupHandler, never()).getAllGroups();
  }

  @Test
  public void selectableGroupsOfAnAdministratorMatchASpaceOnItsCurrentNameAndAGroupNoSpaceHoldsOnItsLabel() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    String renamed = "/spaces/marseille";
    String orphan = "/spaces/orphan";
    group(renamed, "marseille", "Old name");
    space(renamed, "5", "Harbour team");
    group(orphan, "orphan", "Phantom team");
    searchable(List.of(groupHandler.findGroupById(renamed), groupHandler.findGroupById(orphan)));

    // a renamed space is found by its display name, never by its group's old label
    assertEquals(List.of(new PeopleDirectoryGroup(renamed, "Harbour team")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "harbour", null, ADMIN));
    assertEquals(List.of(),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "old", null, ADMIN));
    // a space group no space holds is found by its group label, before the
    // groups of the spaces found by name that the store's search left out
    assertEquals(List.of(new PeopleDirectoryGroup(orphan, "Phantom team"), new PeopleDirectoryGroup(renamed, "Harbour team")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "team", null, ADMIN));
  }

  @Test
  public void selectableGroupsOfAnAdministratorSearchTheSpaceNamesWithinTheHeldAndSuggestedBound() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    searchable(List.of(groupHandler.findGroupById(PARIS)));

    peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "paris", null, ADMIN);

    verify(spaceService).getSpaceGroupIdsByDisplayName("paris",
                                                       PeopleDirectoryService.MAX_GROUPS
                                                           + PeopleDirectoryService.MAX_GROUPS_SUGGESTED);
  }

  @Test
  public void selectableGroupsOfAnAdministratorMatchASpaceTheNameSearchMissedOnItsLabelAndCurrentName() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    String renamed = "/spaces/marseille";
    group(renamed, "marseille", "Old name");
    space(renamed, "5", "Harbour team");
    searchable(List.of(groupHandler.findGroupById(PARIS), groupHandler.findGroupById(renamed)));
    // the bounded or database-collated space name search returned neither space
    when(spaceService.getSpaceGroupIdsByDisplayName(anyString(), anyInt())).thenReturn(List.of());

    // a space whose group label and current name both match, and not its id,
    // is still found
    assertEquals(List.of(new PeopleDirectoryGroup(PARIS, "Paris office")),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "OFFICE", null, ADMIN));
    // a space renamed since is not found by its group's old label
    assertEquals(List.of(),
                 peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "old", null, ADMIN));
  }

  @Test
  public void selectableGroupsOfAnAdministratorReadTheSpaceOfTheKeptGroupsOnly() throws Exception {
    when(userAcl.hasEditPermission(page, identities.get(ADMIN))).thenReturn(true);
    List<Group> groups = new ArrayList<>();
    for (int i = 0; i < 300; i++) {
      String groupId = "/spaces/s" + i;
      group(groupId, "s" + i, "Team " + i);
      space(groupId, String.valueOf(100 + i), "Team " + i);
      groups.add(groupHandler.findGroupById(groupId));
    }
    searchable(groups);

    // a query few groups match, the slow case: every space read before the bound
    assertSelectableGroupsReadAtMost20Spaces("team 29",
                                             IntStream.concat(IntStream.of(29), IntStream.range(290, 300))
                                                      .mapToObj(i -> new PeopleDirectoryGroup("/spaces/s" + i, "Team " + i))
                                                      .toList());
    assertSelectableGroupsReadAtMost20Spaces("nobody", List.of());
    assertSelectableGroupsReadAtMost20Spaces("",
                                             IntStream.range(0, 20)
                                                      .mapToObj(i -> new PeopleDirectoryGroup("/spaces/s" + i, "Team " + i))
                                                      .toList());
  }

  private void assertSelectableGroupsReadAtMost20Spaces(String query,
                                                        List<PeopleDirectoryGroup> expected) throws IllegalAccessException {
    clearInvocations(spaceService);
    assertEquals(expected, peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, query, null, ADMIN));
    verify(spaceService, atMost(20)).getSpaceByGroupId(anyString());
  }

  @Test
  public void selectableGroupsAreRefusedWithoutTheEditRightOrTheGroupRight() {
    when(userAcl.hasEditPermission(page, identities.get(EDITOR))).thenReturn(true);
    assertThrows(IllegalAccessException.class,
                 () -> peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "", null, EDITOR));

    when(userAcl.hasEditPermission(page, identities.get(MANAGER))).thenReturn(false);
    assertThrows(IllegalAccessException.class,
                 () -> peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "", null, MANAGER));
  }

  @Test
  public void searchFiltersTheDirectoryByTheLiveStoredGroups() throws Exception {
    when(userAcl.hasAccessPermission(page, identities.get(EDITOR))).thenReturn(true);
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), any(), eq(true))).thenReturn(users);

    peopleDirectoryService.search(PAGE_KEY,
                                  SITE_KEY,
                                  WINDOW_ID,
                                  "{}",
                                  null,
                                  "[" + entry(HR, null) + "," + entry(GONE, null) + "]",
                                  null,
                                  null,
                                  "",
                                  Map.of(),
                                  false,
                                  EDITOR,
                                  0,
                                  12);

    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(identityManager).getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), filter.capture(), eq(true));
    assertEquals(List.of(HR), filter.getValue().getDirectoryFilter().getGroups());
    assertTrue(filter.getValue().getDirectoryFilter().getAttributes().isEmpty());
    assertFalse(filter.getValue().isEmpty());
  }

  @Test
  public void searchOfADirectoryWhoseGroupsAllVanishedListsNobody() throws Exception {
    when(userAcl.hasAccessPermission(page, identities.get(EDITOR))).thenReturn(true);
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), any(), eq(true))).thenReturn(users);

    peopleDirectoryService.search(PAGE_KEY, SITE_KEY, WINDOW_ID, "{}", null, stored(GONE, null), null, null, "", Map.of(), false, EDITOR, 0, 12);

    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(identityManager).getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), filter.capture(), eq(true));
    assertEquals(List.of(), filter.getValue().getDirectoryFilter().getGroups());
  }

  @Test
  public void groupsToSetMarkerListsNobodyWhateverTheStoredGroups() {
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter(null, "true"));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter("[]", " true "));
    assertEquals(List.of(), peopleDirectoryService.getGroupFilter(stored(HR, null), "true"));
    // no marker, or any other value: the stored groups apply
    assertNull(peopleDirectoryService.getGroupFilter(null, null));
    assertNull(peopleDirectoryService.getGroupFilter("[]", "false"));
    assertNull(peopleDirectoryService.getGroupFilter(null, "yes"));
    assertEquals(List.of(HR), peopleDirectoryService.getGroupFilter(stored(HR, null), null));
    assertTrue(peopleDirectoryService.isGroupsToSet("true"));
    assertFalse(peopleDirectoryService.isGroupsToSet(null));
    assertFalse(peopleDirectoryService.isGroupsToSet("false"));
  }

  @Test
  public void searchOfADirectoryMadeFromATemplateListsNobodyUntilItsGroupsAreSet() throws Exception {
    when(userAcl.hasAccessPermission(page, identities.get(EDITOR))).thenReturn(true);
    when(identityManager.getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), any(), eq(true))).thenReturn(users);

    peopleDirectoryService.search(PAGE_KEY, SITE_KEY, WINDOW_ID, "{}", null, null, "true", null, "", Map.of(), false, EDITOR, 0, 12);

    ArgumentCaptor<ProfileFilter> filter = ArgumentCaptor.forClass(ProfileFilter.class);
    verify(identityManager).getIdentitiesByProfileFilter(eq(OrganizationIdentityProvider.NAME), filter.capture(), eq(true));
    assertEquals(List.of(), filter.getValue().getDirectoryFilter().getGroups());
  }

  @Test
  public void editorGroupsShowTheGroupsToSetMarkerAsAFilterWithNoChipToWhoMaySetGroups() {
    for (String username : List.of(MANAGER, ADMIN)) {
      PeopleDirectoryEditorGroups editorGroups = peopleDirectoryService.getEditorGroups(null, "true", username);
      assertTrue(username, editorGroups.unresolvableGroups());
      assertTrue(username, editorGroups.missingGroups());
      assertFalse(username, editorGroups.groupFilterInvalid());
      assertEquals(username, List.of(), editorGroups.groups());
      assertFalse(username, peopleDirectoryService.getEditorGroups(null, null, username).unresolvableGroups());
    }
    // an editor who may not set groups cannot clear it, and is only told
    // that the directory misses groups
    assertFalse(peopleDirectoryService.getEditorGroups(null, "true", EDITOR).unresolvableGroups());
    assertTrue(peopleDirectoryService.getEditorGroups(null, "true", EDITOR).missingGroups());
    assertFalse(peopleDirectoryService.getEditorGroups(null, null, EDITOR).missingGroups());
  }

  @Test
  public void onlyASaveOfTheGroupFilterByWhoMaySetGroupsClearsTheGroupsToSetMarker() {
    // groups set, or the group filter turned OFF, by who may set groups
    assertTrue(peopleDirectoryService.clearsGroupsToSet("[\"" + PARIS + "\"]", MANAGER));
    assertTrue(peopleDirectoryService.clearsGroupsToSet("[]", ADMIN));
    // a save that posts no group filter, or one by an editor who may not set groups
    assertFalse(peopleDirectoryService.clearsGroupsToSet(null, ADMIN));
    assertFalse(peopleDirectoryService.clearsGroupsToSet("[]", EDITOR));
    assertFalse(peopleDirectoryService.clearsGroupsToSet("[\"" + PARIS + "\"]", EDITOR));
  }

  @Test
  public void anyKnownUserButAnExternalOneMaySetTheFilterOptions() {
    externalUser();

    assertTrue(peopleDirectoryService.canSetFilterOptions(EDITOR));
    assertTrue(peopleDirectoryService.canSetFilterOptions(MANAGER));
    assertTrue(peopleDirectoryService.canSetFilterOptions(ADMIN));
    assertFalse(peopleDirectoryService.canSetFilterOptions(EXTERNAL));
    assertFalse(peopleDirectoryService.canSetFilterOptions(null));
    // so an external editor's save never clears the attribute filter's marker
    assertTrue(peopleDirectoryService.clearsAttributeFilterToSet("{}", EDITOR));
    assertFalse(peopleDirectoryService.clearsAttributeFilterToSet("{}", EXTERNAL));
    assertFalse(peopleDirectoryService.canSetFilterOptions("unknown"));
  }

  @Test
  public void anExternalManagerOrAdministratorMayNotSetTheGroupFilter() throws Exception {
    Identity external = externalUser();
    when(userAcl.hasEditPermission(page, external)).thenReturn(true);
    // an external manager of Paris, who edits the page: lenient, the guard
    // refuses before the managed groups are read, the guard-removed mutant
    // reads them
    lenient().when(userPermissionService.getPermissionTokens(EXTERNAL)).thenReturn(List.of(MANAGER_TYPE + ":" + PARIS));
    String stored = stored(ADMIN_GROUP, null);

    assertFalse(peopleDirectoryService.canSetGroupFilter(EXTERNAL));
    // the stored filter is kept, whatever is posted, and the marker stays
    assertEquals(stored, peopleDirectoryService.normalizeGroupFilter("[]", stored, EXTERNAL));
    assertEquals(stored, peopleDirectoryService.normalizeGroupFilter("[\"" + PARIS + "\"]", stored, EXTERNAL));
    assertFalse(peopleDirectoryService.clearsGroupsToSet("[]", EXTERNAL));
    assertThrows(IllegalAccessException.class,
                 () -> peopleDirectoryService.getSelectableGroups(PAGE_KEY, SITE_KEY, WINDOW_ID, "", null, EXTERNAL));
    // the drawer gets none of the stored groups as chips
    PeopleDirectoryEditorGroups editorGroups = peopleDirectoryService.getEditorGroups(stored(PARIS, "3"), null, EXTERNAL);
    assertTrue(editorGroups.groups().isEmpty());
    assertEquals(0, editorGroups.otherGroupsCount());

    // an external administrator neither
    lenient().when(userAcl.isAdministrator(external)).thenReturn(true);
    assertFalse(peopleDirectoryService.canSetGroupFilter(EXTERNAL));
  }

  @Test
  public void anExternalPageEditorGetsNoAttributeValues() {
    Identity external = externalUser();
    when(userAcl.hasEditPermission(page, external)).thenReturn(true);

    assertTrue(peopleDirectoryService.canEditSettings(PAGE_KEY, SITE_KEY, WINDOW_ID, EXTERNAL));
    assertThrows(IllegalAccessException.class,
                 () -> peopleDirectoryService.getAttributeValues(PAGE_KEY,
                                                                 SITE_KEY,
                                                                 WINDOW_ID,
                                                                 "city",
                                                                 "",
                                                                 EXTERNAL,
                                                                 Locale.ENGLISH));
    verify(profilePropertyService, never()).getPropertySettings();
    verify(profileSearchConnector, never()).getAttributeValues(any(), anyBoolean(), any(), anyInt());
  }

  /**
   * @return the ACL identity of {@link #EXTERNAL}, a member of
   *         {@code /platform/externals}
   */
  private Identity externalUser() {
    Identity identity = mock(Identity.class);
    identities.put(EXTERNAL, identity);
    lenient().when(identity.getGroups()).thenReturn(Set.of(SpaceUtils.PLATFORM_EXTERNALS_GROUP));
    lenient().when(userAcl.getUserIdentity(EXTERNAL)).thenReturn(identity);
    lenient().when(userAcl.isAdministrator(identity)).thenReturn(false);
    return identity;
  }

  /**
   * The store's group search over the given groups, as the shipped
   * configuration answers it ({@code exo.idm.search.notCaseSensitive} at
   * {@code true}): the groups whose name or stored label contains the
   * keyword, ignoring case.
   */
  private void searchable(List<Group> groups) throws Exception {
    lenient().when(groupHandler.findGroupsByKeyword(anyString()))
             .thenAnswer(invocation -> {
               String keyword = invocation.getArgument(0);
               return new ListAccessImpl<>(Group.class,
                                           groups.stream()
                                                 .filter(group -> StringUtils.containsIgnoreCase(group.getGroupName(), keyword)
                                                     || StringUtils.containsIgnoreCase(group.getLabel(), keyword))
                                                 .toList());
             });
  }

  private void group(String groupId, String name, String label) throws Exception {
    Group group = mock(Group.class);
    lenient().when(group.getId()).thenReturn(groupId);
    lenient().when(group.getGroupName()).thenReturn(name);
    lenient().when(group.getLabel()).thenReturn(label);
    lenient().when(groupHandler.findGroupById(groupId)).thenReturn(group);
  }

  private void space(String groupId, String id, String displayName) {
    Space space = new Space();
    space.setId(id);
    space.setDisplayName(displayName);
    space.setGroupId(groupId);
    lenient().when(spaceService.getSpaceByGroupId(groupId)).thenReturn(space);
    spaceNames.put(groupId, displayName);
  }

  private static String stored(String groupId, String spaceId) {
    return "[" + entry(groupId, spaceId) + "]";
  }

  private static String entry(String groupId, String spaceId) {
    return new JSONObject().put("groupId", groupId).put("spaceId", spaceId == null ? JSONObject.NULL : spaceId).toString();
  }

  private Page pageHolding(String windowId) {
    Application application = new Application(windowId);
    Container container = new Container();
    container.setChildren(new ArrayList<ModelObject>(List.of(application)));
    Page holdingPage = new Page();
    holdingPage.setChildren(new ArrayList<ModelObject>(List.of(container)));
    return holdingPage;
  }
}
