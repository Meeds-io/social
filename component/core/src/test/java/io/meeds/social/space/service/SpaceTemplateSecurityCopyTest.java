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
package io.meeds.social.space.service;

import static org.junit.Assert.assertThrows;

import java.util.HashMap;
import java.util.Map;

import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;
import org.exoplatform.social.core.space.SpaceException;
import org.exoplatform.social.core.space.SpaceException.Code;
import org.exoplatform.social.core.space.model.Space;

import io.meeds.social.space.security.model.SpaceSecuritySettings;
import io.meeds.social.space.security.service.SpaceSecurityService;
import io.meeds.social.space.template.model.SpaceTemplate;
import io.meeds.social.space.template.storage.SpaceTemplateStorage;
import io.meeds.social.space.template.storage.SpaceTemplateStorageMock;

/**
 * A space takes its template's space security settings when it is created
 * (EXO-93237): the keys of {@link SpaceSecuritySettings#KEYS} present on the
 * template's committed row, stored with the space's row, and nothing of the
 * creation request's extended properties. The template's later changes leave
 * the space as it is.
 */
public class SpaceTemplateSecurityCopyTest extends AbstractCoreTest {

  private static final String       CREATOR           = "root";

  private static final String       CHAT_AUTHORIZED   = "meeds.chat.authorized";

  private static final String       LIMIT_ACCESS      = SpaceSecuritySettings.LIMIT_ACCESS_MANAGEMENT_KEY;

  private static final String       KEEP_INSIDE       = SpaceSecuritySettings.KEEP_DOCUMENTS_INSIDE_KEY;

  private static final String       EXTERNAL_MEMBERS  = SpaceSecuritySettings.EXTERNAL_MEMBERS_ALLOWED_KEY;

  private SpaceStorage              spaceStorage;

  private SpaceSecurityService      spaceSecurityService;

  private SpaceTemplateStorageMock  spaceTemplateStorage;

  private SpaceTemplate             template;

  // the default template is one container singleton shared by every class of
  // the suite: its extended properties are put back in tearDown
  private Map<String, String>       defaultExtendedProperties;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    spaceStorage = getService(SpaceStorage.class);
    spaceSecurityService = getService(SpaceSecurityService.class);
    spaceTemplateStorage = (SpaceTemplateStorageMock) getService(SpaceTemplateStorage.class);
    createIdentity(CREATOR);
    template = spaceTemplateStorage.getSpaceTemplate(0);
    defaultExtendedProperties = template.getExtendedProperties();
  }

  @Override
  protected void tearDown() throws Exception {
    spaceTemplateStorage.clearCommittedExtendedProperties();
    template.setExtendedProperties(defaultExtendedProperties);
    spaceTemplateStorage.updateSpaceTemplate(template);
    super.tearDown();
  }

  public void testSpaceTakesTheTemplateSecuritySettings() throws Exception {
    setTemplateProperties(Map.of(LIMIT_ACCESS, "true", KEEP_INSIDE, "true", CHAT_AUTHORIZED, "true"));

    Space space = createSpace("Protected space");

    Map<String, String> stored = storedProperties(space);
    assertEquals("true", stored.get(LIMIT_ACCESS));
    assertEquals("true", stored.get(KEEP_INSIDE));
    assertFalse("a key other than the security ones is not copied", stored.containsKey(CHAT_AUTHORIZED));
    SpaceSecuritySettings settings = spaceSecurityService.getSettings(space.getSpaceId());
    assertTrue(settings.isLimitAccessManagementOn());
    assertTrue(settings.isKeepDocumentsInsideOn());
  }

  public void testSpaceFromATemplateSettingNoSecuritySettingHasNone() throws Exception {
    setTemplateProperties(Map.of(CHAT_AUTHORIZED, "true"));

    Space space = createSpace("Open space");

    Map<String, String> stored = storedProperties(space);
    SpaceSecuritySettings.KEYS.forEach(key -> assertFalse(key, stored.containsKey(key)));
    SpaceSecuritySettings settings = spaceSecurityService.getSettings(space.getSpaceId());
    assertFalse(settings.isLimitAccessManagementOn());
    assertFalse(settings.isKeepDocumentsInsideOn());
  }

  public void testTemplateChangedAfterCreationLeavesTheSpace() throws Exception {
    setTemplateProperties(Map.of(KEEP_INSIDE, "true"));
    Space space = createSpace("Created before the change");

    setTemplateProperties(Map.of(KEEP_INSIDE, "false", LIMIT_ACCESS, "true"));

    Map<String, String> stored = storedProperties(space);
    assertEquals("true", stored.get(KEEP_INSIDE));
    assertFalse(stored.containsKey(LIMIT_ACCESS));
  }

  /**
   * The templates cache of a server may still hold a template that another
   * server's write changed: the space takes the committed row, in both
   * directions.
   */
  public void testSpaceTakesTheCommittedRowNotTheCachedTemplate() throws Exception {
    setTemplateProperties(Map.of(KEEP_INSIDE, "false"));
    spaceTemplateStorage.setCommittedExtendedProperties(template.getId(), Map.of(KEEP_INSIDE, "true"));
    Space keptInside = createSpace("Kept inside by its row");

    setTemplateProperties(Map.of(EXTERNAL_MEMBERS, "true"));
    spaceTemplateStorage.setCommittedExtendedProperties(template.getId(), Map.of(EXTERNAL_MEMBERS, "false"));
    Space closedToExternals = createSpace("Closed to externals by its row");

    assertEquals("true", storedProperties(keptInside).get(KEEP_INSIDE));
    assertEquals("false", storedProperties(closedToExternals).get(EXTERNAL_MEMBERS));
  }

  public void testCreationRequestPropertiesAreNotCopied() throws Exception {
    setTemplateProperties(Map.of());
    Space space = newSpace("Requested settings");
    space.setExtendedProperties(new HashMap<>(Map.of(KEEP_INSIDE, "true", EXTERNAL_MEMBERS, "false", "custom", "value")));

    Space created = spaceService.createSpace(space, CREATOR, null);

    Map<String, String> stored = storedProperties(created);
    assertFalse(stored.containsKey(KEEP_INSIDE));
    assertFalse(stored.containsKey(EXTERNAL_MEMBERS));
    assertFalse(stored.containsKey("custom"));
  }

  public void testExternalMembersSettingIsCopied() throws Exception {
    setTemplateProperties(Map.of(EXTERNAL_MEMBERS, "false"));

    Space space = createSpace("Closed to externals");

    assertEquals("false", storedProperties(space).get(EXTERNAL_MEMBERS));
    assertFalse(spaceSecurityService.getSettings(space.getSpaceId()).getExternalMembersAllowed());
  }

  public void testValueOtherThanTrueIsStoredFalse() throws Exception {
    setTemplateProperties(Map.of(KEEP_INSIDE, "yes", LIMIT_ACCESS, "TRUE"));

    Space space = createSpace("Normalised values");

    Map<String, String> stored = storedProperties(space);
    assertEquals("false", stored.get(KEEP_INSIDE));
    assertEquals("true", stored.get(LIMIT_ACCESS));
  }

  /**
   * A template whose row is gone while the cache still answers it refuses the
   * creation before the space's group is created: the same name is then free
   * for the next creation, which gets the group the refused one would have
   * had. No product path removes a template's row today, a deleted template
   * being only flagged: this pins the handling of the storage's
   * ObjectNotFoundException.
   */
  public void testGoneTemplateRowRefusesTheCreationWithNoGroupLeft() throws Exception {
    setTemplateProperties(Map.of(KEEP_INSIDE, "true"));
    spaceTemplateStorage.setCommittedExtendedProperties(template.getId(), null);

    SpaceException refusal = assertThrows(SpaceException.class, () -> createSpace("Template gone space"));

    assertEquals(Code.UNKNOWN_SPACE_TEMPLATE, refusal.getCode());
    assertNull(getService(OrganizationService.class).getGroupHandler().findGroupById("/spaces/template_gone_space"));

    spaceTemplateStorage.clearCommittedExtendedProperties();
    Space created = createSpace("Template gone space");
    assertEquals("/spaces/template_gone_space", created.getGroupId());
  }

  private void setTemplateProperties(Map<String, String> properties) {
    template.setExtendedProperties(new HashMap<>(properties));
    template = spaceTemplateStorage.updateSpaceTemplate(template);
  }

  private Space createSpace(String displayName) throws SpaceException {
    return spaceService.createSpace(newSpace(displayName), CREATOR, null);
  }

  private Space newSpace(String displayName) {
    Space space = new Space();
    space.setDisplayName(displayName);
    space.setDescription(displayName);
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PRIVATE);
    // 0 answers the storage mock's default template and stores no template id:
    // the mock holds no SOC_SPACE_TEMPLATES row for SOC_SPACES' foreign key
    space.setTemplateId(0);
    return space;
  }

  private Map<String, String> storedProperties(Space space) throws Exception {
    restartTransaction();
    return spaceStorage.getSpaceExtendedProperties(space.getSpaceId());
  }

}
