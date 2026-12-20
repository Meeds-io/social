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
package io.meeds.social.cms.service;

import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.Random;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.component.test.AbstractKernelTest;
import org.exoplatform.component.test.ConfigurationUnit;
import org.exoplatform.component.test.ConfiguredBy;
import org.exoplatform.component.test.ContainerScope;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.page.PageState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.services.security.MembershipEntry;

import io.meeds.portal.plugin.PagePermissionPlugin;

@ConfiguredBy({
                @ConfigurationUnit(scope = ContainerScope.ROOT,
                    path = "conf/configuration.xml"),
                @ConfigurationUnit(scope = ContainerScope.ROOT,
                    path = "conf/exo.social.component.core-local-root-configuration.xml"),
                @ConfigurationUnit(scope = ContainerScope.PORTAL,
                    path = "conf/portal/configuration.xml"),
                @ConfigurationUnit(scope = ContainerScope.PORTAL,
                    path = "conf/exo.social.component.core-local-configuration.xml"),
})
public class CMSServiceTest extends AbstractKernelTest { // NOSONAR

  protected static final Random RANDOM               = new Random();

  private static final String   CONTENT_TYPE         = "contentType";

  private static final String   USERS_GROUP          = "*:/platform/users";

  private static final String   ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String   USERNAME             = "testuser";

  private CMSServiceImpl        cmsService;

  private LayoutService         layoutService;

  private IdentityRegistry      identityRegistry;

  private static final long     SPACE_ID             = 3l;

  private static final long     USER_IDENTITY_ID     = 333l;

  private static final String   CLAIMED_SITE         = "cmsClaimedSite";

  /**
   * The type of the settings the page-rights plugin tests save: the container
   * keeps every setting, and another test counts those of
   * {@link #CONTENT_TYPE}
   */
  private static final String   PLUGIN_TESTS_TYPE    = "pluginTestsContentType";

  /**
   * Registered once in the container's UserACL, which keeps its plugins: it
   * claims {@link #CLAIMED_SITE} only, and each test stubs its answers
   */
  private static PagePermissionPlugin claimingPlugin;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    cmsService = getContainer().getComponentInstanceOfType(CMSServiceImpl.class);
    layoutService = getContainer().getComponentInstanceOfType(LayoutService.class);
    identityRegistry = getContainer().getComponentInstanceOfType(IdentityRegistry.class);
    begin();
  }

  @Override
  protected void tearDown() throws Exception {
    end();
    super.tearDown();
  }

  public void testSaveSetting() throws ObjectAlreadyExistsException {
    String settingName = "testSaveSetting" + RANDOM.nextLong();
    String pageName = "testCMSSaveSetting";
    assertFalse(cmsService.isSettingNameExists(CONTENT_TYPE, settingName));

    String pageReference = createPage(pageName, UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    assertThrows(IllegalArgumentException.class,
                 () -> cmsService.saveSettingName(null, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID));
    assertThrows(IllegalArgumentException.class,
                 () -> cmsService.saveSettingName(CONTENT_TYPE, null, pageReference, SPACE_ID, USER_IDENTITY_ID));
    assertThrows(IllegalArgumentException.class,
                 () -> cmsService.saveSettingName(CONTENT_TYPE, settingName, null, SPACE_ID, USER_IDENTITY_ID));
    cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);
    assertThrows(ObjectAlreadyExistsException.class,
                 () -> cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID));
    assertTrue(cmsService.isSettingNameExists(CONTENT_TYPE, settingName));
  }

  public void testHasAccessPermission() throws ObjectAlreadyExistsException {
    String settingName = "testHasAccessPermission1" + RANDOM.nextLong();
    String pageName = "testHasAccessPermission1";
    assertFalse(cmsService.hasAccessPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));

    String pageReference = createPage(pageName, UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);

    assertTrue(cmsService.hasAccessPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));
    assertTrue(cmsService.hasAccessPermission(null, CONTENT_TYPE, settingName));

    settingName = "testHasAccessPermission2" + RANDOM.nextLong();
    pageName = "testHasAccessPermission2";
    pageReference = createPage(pageName, USERS_GROUP, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);

    assertTrue(cmsService.hasAccessPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));
    assertFalse(cmsService.hasAccessPermission(null, CONTENT_TYPE, settingName));

    settingName = "testHasAccessPermission3" + RANDOM.nextLong();
    pageName = "testHasAccessPermission3";
    pageReference = createPage(pageName, ADMINISTRATORS_GROUP, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);

    assertTrue(cmsService.hasAccessPermission(registerAdministratorUser(USERNAME), CONTENT_TYPE, settingName));
    assertFalse(cmsService.hasAccessPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));
    assertFalse(cmsService.hasAccessPermission(null, CONTENT_TYPE, settingName));
  }

  public void testHasEditPermission() throws ObjectAlreadyExistsException {
    String settingName = "testHasEditPermission1" + RANDOM.nextLong();
    String pageName = "testHasEditPermission1";
    assertFalse(cmsService.hasEditPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));

    String pageReference = createPage(pageName, UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);

    assertFalse(cmsService.hasEditPermission(registerInternalUser(USERNAME), CONTENT_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(null, CONTENT_TYPE, settingName));
    assertTrue(cmsService.hasEditPermission(registerAdministratorUser(USERNAME), CONTENT_TYPE, settingName));
  }

  public void testGetSettingsByType() throws ObjectAlreadyExistsException {
    String otherType = "otherContentType" + RANDOM.nextLong();
    assertTrue(cmsService.getSettingsByType(CONTENT_TYPE).isEmpty());

    String settingName1 = "testGetSettingsByType1" + RANDOM.nextLong();
    String pageReference1 = createPage("testGetSettingsByType1", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName1, pageReference1, SPACE_ID, USER_IDENTITY_ID);

    String settingName2 = "testGetSettingsByType2" + RANDOM.nextLong();
    String pageReference2 = createPage("testGetSettingsByType2", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(CONTENT_TYPE, settingName2, pageReference2, SPACE_ID, USER_IDENTITY_ID);

    String otherSettingName = "testGetSettingsByTypeOther" + RANDOM.nextLong();
    String otherPageReference = createPage("testGetSettingsByTypeOther", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(otherType, otherSettingName, otherPageReference, SPACE_ID, USER_IDENTITY_ID);

    assertEquals(2, cmsService.getSettingsByType(CONTENT_TYPE).size());
    assertTrue(cmsService.getSettingsByType(CONTENT_TYPE)
                         .stream()
                         .anyMatch(setting -> settingName1.equals(setting.getName()) && pageReference1.equals(setting.getPageReference())));
    assertTrue(cmsService.getSettingsByType(CONTENT_TYPE)
                         .stream()
                         .anyMatch(setting -> settingName2.equals(setting.getName()) && pageReference2.equals(setting.getPageReference())));
    assertEquals(1, cmsService.getSettingsByType(otherType).size());
  }

  public void testGetSettingsByTypeAndPageReference() throws ObjectAlreadyExistsException {
    String pageReference1 = createPage("testGetSettingsByTypeAndPageReference1", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    String pageReference2 = createPage("testGetSettingsByTypeAndPageReference2", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    assertTrue(cmsService.getSettingsByTypeAndPageReference(CONTENT_TYPE, pageReference1).isEmpty());

    String settingName1 = "testGetSettingsByTypeAndPageReference1" + RANDOM.nextLong();
    cmsService.saveSettingName(CONTENT_TYPE, settingName1, pageReference1, SPACE_ID, USER_IDENTITY_ID);

    String settingName2 = "testGetSettingsByTypeAndPageReference2" + RANDOM.nextLong();
    cmsService.saveSettingName(CONTENT_TYPE, settingName2, pageReference2, SPACE_ID, USER_IDENTITY_ID);

    assertEquals(1, cmsService.getSettingsByTypeAndPageReference(CONTENT_TYPE, pageReference1).size());
    assertEquals(settingName1, cmsService.getSettingsByTypeAndPageReference(CONTENT_TYPE, pageReference1).get(0).getName());
    assertEquals(1, cmsService.getSettingsByTypeAndPageReference(CONTENT_TYPE, pageReference2).size());
    assertEquals(settingName2, cmsService.getSettingsByTypeAndPageReference(CONTENT_TYPE, pageReference2).get(0).getName());
  }

  /**
   * On a site a page-rights plugin claims, the read of a content is the
   * page's view as the plugin answers it: an expression open to everyone
   * admits nobody, and neither do the content managers' groups.
   */
  public void testAClaimedSitesContentIsReadByWhomThePluginAdmits() throws ObjectAlreadyExistsException {
    PagePermissionPlugin plugin = claimSite();
    String settingName = "testClaimedRead" + RANDOM.nextLong();
    String pageReference = createPage(CLAIMED_SITE, "testClaimedRead", UserACL.EVERYONE, USERS_GROUP);
    PageKey pageKey = PageKey.parse(pageReference);
    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);
    Identity user = registerInternalUser(USERNAME);
    Identity publisher = registerPublisher("cmsPublisher");
    Identity administrator = registerPlatformAdministrator("cmsAdministrator");

    assertFalse(cmsService.hasAccessPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasAccessPermission(user, pageReference, SPACE_ID));
    assertFalse(cmsService.hasAccessPermission(publisher, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasAccessPermission(null, PLUGIN_TESTS_TYPE, settingName));
    assertTrue("UserACL admits an administrator before the plugin",
               cmsService.hasAccessPermission(administrator, PLUGIN_TESTS_TYPE, settingName));

    when(plugin.hasAccessPermission(pageKey, user)).thenReturn(true);

    assertTrue(cmsService.hasAccessPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.hasAccessPermission(user, pageReference, SPACE_ID));
    assertFalse(cmsService.hasAccessPermission(publisher, PLUGIN_TESTS_TYPE, settingName));
  }

  /**
   * On a claimed site the write of a content is the plugin's content answer
   * for that type and name, alone: an administrator, a platform publisher
   * and a holder of the page's edit expression are refused what it refuses.
   */
  public void testAClaimedSitesContentIsWrittenByWhomThePluginsContentAnswerAdmits() throws ObjectAlreadyExistsException {
    PagePermissionPlugin plugin = claimSite();
    String settingName = "testClaimedWrite" + RANDOM.nextLong();
    String pageReference = createPage(CLAIMED_SITE, "testClaimedWrite", UserACL.EVERYONE, USERS_GROUP);
    PageKey pageKey = PageKey.parse(pageReference);
    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, settingName, pageReference, SPACE_ID, USER_IDENTITY_ID);
    Identity user = registerInternalUser(USERNAME);
    Identity publisher = registerPublisher("cmsPublisher");
    Identity administrator = registerPlatformAdministrator("cmsAdministrator");
    when(plugin.hasEditPermission(pageKey, user)).thenReturn(true);
    when(plugin.hasWritePermission(any(), nullable(Identity.class))).thenReturn(true);

    assertFalse(cmsService.hasEditPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(publisher, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(administrator, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(administrator, pageReference, SPACE_ID, PLUGIN_TESTS_TYPE, settingName));

    when(plugin.hasContentEditPermission(pageKey, PLUGIN_TESTS_TYPE, settingName, user)).thenReturn(true);
    when(plugin.hasContentEditPermission(pageKey, PLUGIN_TESTS_TYPE, settingName, administrator)).thenReturn(true);

    assertTrue(cmsService.hasEditPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.hasEditPermission(user, pageReference, SPACE_ID, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.hasEditPermission(administrator, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(publisher, PLUGIN_TESTS_TYPE, settingName));
    assertFalse("another content of the same page",
                cmsService.hasEditPermission(user, pageReference, SPACE_ID, PLUGIN_TESTS_TYPE, settingName + "other"));

    Identity visitor = new Identity(IdentityConstants.ANONIM);
    assertFalse(cmsService.hasEditPermission(visitor, pageReference, SPACE_ID, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(null, pageReference, SPACE_ID, PLUGIN_TESTS_TYPE, settingName));
    verify(plugin, never()).hasContentEditPermission(pageKey, PLUGIN_TESTS_TYPE, settingName, visitor);
    verify(plugin, never()).hasContentEditPermission(pageKey, PLUGIN_TESTS_TYPE, settingName, null);
  }

  /**
   * The form naming a page and no content follows, on a claimed site, the
   * page's own write: its edit permission and the plugin's write answer,
   * which an administrator needs too.
   */
  public void testAClaimedSitesPageFormFollowsThePagesWrite() throws ObjectAlreadyExistsException {
    PagePermissionPlugin plugin = claimSite();
    String pageReference = createPage(CLAIMED_SITE, "testClaimedPageForm", UserACL.EVERYONE, USERS_GROUP);
    PageKey pageKey = PageKey.parse(pageReference);
    Identity user = registerInternalUser(USERNAME);
    Identity publisher = registerPublisher("cmsPublisher");
    Identity administrator = registerPlatformAdministrator("cmsAdministrator");
    when(plugin.hasEditPermission(pageKey, user)).thenReturn(true);

    assertFalse(cmsService.hasEditPermission(user, pageReference, SPACE_ID));
    assertFalse(cmsService.hasEditPermission(administrator, pageReference, SPACE_ID));
    assertFalse(cmsService.hasEditPermission(publisher, pageReference, SPACE_ID));

    when(plugin.hasWritePermission(pageKey, user)).thenReturn(true);
    when(plugin.hasWritePermission(pageKey, administrator)).thenReturn(true);
    when(plugin.hasWritePermission(pageKey, publisher)).thenReturn(true);

    assertTrue(cmsService.hasEditPermission(user, pageReference, SPACE_ID));
    assertTrue(cmsService.hasEditPermission(administrator, pageReference, SPACE_ID));
    assertFalse("the page's write needs its edit permission, which the plugin refuses the publisher",
                cmsService.hasEditPermission(publisher, pageReference, SPACE_ID));
  }

  /**
   * On a site no plugin claims, the form naming a content answers as the
   * page form does, content managers included, and the plugin is not asked.
   */
  public void testAnUnclaimedSitesContentKeepsThePagesRights() throws ObjectAlreadyExistsException {
    PagePermissionPlugin plugin = claimSite();
    String settingName = "testUnclaimedWrite" + RANDOM.nextLong();
    String pageReference = createPage("testUnclaimedWrite", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, settingName, pageReference, 0, USER_IDENTITY_ID);
    Identity user = registerInternalUser(USERNAME);
    Identity publisher = registerPublisher("cmsPublisher");

    assertTrue(cmsService.hasAccessPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(user, pageReference, 0, PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.hasEditPermission(user, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.hasEditPermission(publisher, pageReference, 0, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.hasEditPermission(publisher, PLUGIN_TESTS_TYPE, settingName));
    assertFalse("a reference naming no page is no claimed site's",
                cmsService.hasEditPermission(user, "portal::global", 0, PLUGIN_TESTS_TYPE, settingName));
    verify(plugin, never()).hasAccessPermission(any(), nullable(Identity.class));
    verify(plugin, never()).hasContentEditPermission(any(), any(), any(), nullable(Identity.class));
  }

  /**
   * A setting is deleted by one who may edit it, and by its type and name:
   * a setting of the same name and another type, and another setting of its
   * page, stay.
   */
  public void testDeleteSetting() throws Exception {
    String settingName = "testDeleteSetting" + RANDOM.nextLong();
    String otherName = "testDeleteSettingOther" + RANDOM.nextLong();
    String otherType = "deleteSettingOtherType";
    String pageReference = createPage("testDeleteSetting", UserACL.EVERYONE, ADMINISTRATORS_GROUP);
    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, settingName, pageReference, 0, USER_IDENTITY_ID);
    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, otherName, pageReference, 0, USER_IDENTITY_ID);
    cmsService.saveSettingName(otherType, settingName, pageReference, 0, USER_IDENTITY_ID);
    Identity user = registerInternalUser(USERNAME);
    Identity administrator = registerAdministratorUser("cmsDeleteAdministrator");
    assertNotNull(cmsService.getSetting(PLUGIN_TESTS_TYPE, settingName));

    assertThrows(ObjectNotFoundException.class, () -> cmsService.deleteSetting(administrator, PLUGIN_TESTS_TYPE, "noSuchSetting"));
    assertThrows(IllegalAccessException.class, () -> cmsService.deleteSetting(user, PLUGIN_TESTS_TYPE, settingName));
    assertThrows(IllegalAccessException.class, () -> cmsService.deleteSetting(null, PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.isSettingNameExists(PLUGIN_TESTS_TYPE, settingName));

    cmsService.deleteSetting(administrator, PLUGIN_TESTS_TYPE, settingName);

    assertNull(cmsService.getSetting(PLUGIN_TESTS_TYPE, settingName));
    assertFalse(cmsService.isSettingNameExists(PLUGIN_TESTS_TYPE, settingName));
    assertTrue(cmsService.isSettingNameExists(PLUGIN_TESTS_TYPE, otherName));
    assertTrue(cmsService.isSettingNameExists(otherType, settingName));
    assertEquals(1, cmsService.getSettingsByTypeAndPageReference(PLUGIN_TESTS_TYPE, pageReference).size());
    end();
    begin();
    assertNull("deleted in the store, not only in the cache", cmsService.getSetting(PLUGIN_TESTS_TYPE, settingName));

    cmsService.saveSettingName(PLUGIN_TESTS_TYPE, settingName, pageReference, 0, USER_IDENTITY_ID);
    assertTrue("a deleted name is free again", cmsService.isSettingNameExists(PLUGIN_TESTS_TYPE, settingName));
  }

  private PagePermissionPlugin claimSite() {
    if (claimingPlugin == null) {
      claimingPlugin = mock(PagePermissionPlugin.class);
      getContainer().getComponentInstanceOfType(UserACL.class).addPagePermissionPlugin(claimingPlugin);
    }
    reset(claimingPlugin);
    when(claimingPlugin.isClaimed("portal", CLAIMED_SITE)).thenReturn(true);
    return claimingPlugin;
  }

  private String createPage(String pageName, String accessPermission, String editPermission) {
    return createPage("test", pageName, accessPermission, editPermission);
  }

  private String createPage(String siteName, String pageName, String accessPermission, String editPermission) {
    String siteType = "portal";
    if (layoutService.getPortalConfig(siteName) == null) {
      PortalConfig portal = new PortalConfig();
      portal.setType(siteType);
      portal.setName(siteName);
      portal.setLocale("en");
      portal.setLabel("Test");
      portal.setDescription("Test");
      portal.setAccessPermissions(new String[] { UserACL.EVERYONE });
      layoutService.create(portal);
    }

    PageKey pageKey = new PageKey(siteType, siteName, pageName);
    PageState pageState = new PageState(pageName,
                                        null,
                                        false,
                                        null,
                                        Collections.singletonList(accessPermission),
                                        editPermission);
    layoutService.save(new PageContext(pageKey, pageState));
    return pageKey.format();
  }

  private org.exoplatform.services.security.Identity registerAdministratorUser(String user) {
    org.exoplatform.services.security.Identity identity =
                                                        new org.exoplatform.services.security.Identity(user,
                                                                                                       Arrays.asList(new MembershipEntry("/platform/administrators")));
    identityRegistry.register(identity);
    return identity;
  }

  private Identity registerPlatformAdministrator(String user) {
    UserACL userAcl = getContainer().getComponentInstanceOfType(UserACL.class);
    Identity identity = new Identity(user, Arrays.asList(new MembershipEntry(userAcl.getAdminGroups(), userAcl.getAdminMSType())));
    identityRegistry.register(identity);
    return identity;
  }

  private Identity registerPublisher(String user) {
    Identity identity = new Identity(user,
                                     Arrays.asList(new MembershipEntry("/platform/users"),
                                                   new MembershipEntry("/platform/web-contributors", "publisher")));
    identityRegistry.register(identity);
    return identity;
  }

  private org.exoplatform.services.security.Identity registerInternalUser(String username) {
    org.exoplatform.services.security.Identity identity =
                                                        new org.exoplatform.services.security.Identity(username,
                                                                                                       Arrays.asList(new MembershipEntry("/platform/users")));
    identityRegistry.register(identity);
    return identity;
  }

}
