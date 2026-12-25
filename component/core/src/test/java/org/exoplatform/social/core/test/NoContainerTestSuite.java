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
package org.exoplatform.social.core.test;

import io.meeds.social.cms.listener.PageContentBlockIndexingListenerTest;
import io.meeds.social.cms.listener.PageRemovedIndexingListenerTest;
import io.meeds.social.cms.service.ContentLinkServiceGetLinkTest;
import io.meeds.social.cms.service.ContentLinkServiceImplTest;
import io.meeds.social.cms.service.PageContentBlockPluginServiceImplTest;
import io.meeds.social.cms.service.PageUrlResolverServiceImplTest;
import io.meeds.social.cms.storage.elasticsearch.PageContentIndexingConnectorTest;
import io.meeds.social.cms.storage.elasticsearch.PageContentSearchConnectorTest;
import org.exoplatform.social.core.listeners.UnreadMetadataItemListenerTest;
import org.exoplatform.social.core.listeners.UpdateLoginTimeListenerImplTest;
import org.exoplatform.social.core.listeners.SynchronizedUserProfileListenerTest;
import org.exoplatform.social.core.listeners.AccountKindUsersListenerImplUnitTest;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProviderPopulateProfileTest;
import org.exoplatform.social.core.plugin.PageFavoriteACLPluginTest;
import io.meeds.social.navigation.service.NavigationConfigurationAllowUserHomeTest;
import io.meeds.social.navigation.plugin.SpaceTemplateSidebarItemTest;
import io.meeds.social.navigation.service.NavigationConfigurationSidebarItemsTest;
import io.meeds.social.navigation.storage.NavigationConfigurationStorageTest;
import io.meeds.social.space.invitation.storage.SpaceInvitationLinkLinkStorageTest;
import io.meeds.social.space.listener.SpaceGroupCacheListenerTest;
import io.meeds.social.space.listener.SpaceInvitationLinkLinkJoinListenerTest;
import io.meeds.social.upgrade.RemoveProfilePropertyUpgradePlugin;
import io.meeds.social.space.plugin.SpaceGroupDecoratorPluginTest;
import io.meeds.social.space.template.listener.SpaceTemplateMembershipListenerTest;
import io.meeds.social.space.template.plugin.decorator.SpaceTemplateGroupDecoratorPluginTest;
import org.exoplatform.social.core.profilelabel.CachedProfileLabelStorageTest;
import org.exoplatform.social.core.space.spi.SpaceServiceMockTest;
import org.exoplatform.social.core.binding.spi.GroupSpaceBindingBoundUsersTest;
import io.meeds.social.core.profileproperty.service.ProfileFormFieldServiceTest;
import io.meeds.social.core.profileproperty.service.ProfileFormFieldServiceWiringTest;
import io.meeds.social.core.profileproperty.storage.CachedProfileSettingStorageClusterTest;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;
import org.junit.runners.Suite.SuiteClasses;

import org.exoplatform.social.core.activity.ActivityIndexingServiceConnectorTest;
import org.exoplatform.social.core.activity.ActivitySearchConnectorTest;
import org.exoplatform.social.core.activity.filter.ActivityIteratorTest;
import org.exoplatform.social.core.identity.IdentityResultTest;
import org.exoplatform.social.core.identity.SocialUserSearchServiceImplTest;
import org.exoplatform.social.core.identity.model.GlobalIdTest;
import org.exoplatform.social.core.identity.model.IdentityTest;
import org.exoplatform.social.core.image.ImageUtilsTest;
import org.exoplatform.social.core.jpa.storage.dao.jpa.ShortStreamsTest;
import org.exoplatform.social.core.jpa.storage.entity.PortableSequenceChangelogCoverageTest;
import org.exoplatform.social.core.plugin.ActivityAttachmentPluginTest;
import org.exoplatform.social.core.processor.ActivityResourceBundlePluginTest;
import org.exoplatform.social.core.profile.UserProfileComparatorTest;
import org.exoplatform.social.core.jpa.search.ProfileSearchConnectorDirectoryFilterTest;
import org.exoplatform.social.core.profileproperty.ProfilePropertyHoldersReindexTest;
import org.exoplatform.social.core.relationship.RelationshipTest;
import org.exoplatform.social.core.service.GettingStartedServiceTest;
import org.exoplatform.social.core.storage.StorageUtilsTest;
import org.exoplatform.social.core.metadata.storage.MetadataStorageCacheTest;
import org.exoplatform.social.core.storage.cache.CachedActivityStorageClusterTest;
import org.exoplatform.social.core.storage.cache.CachedActivityStorageTest;

import io.meeds.social.activity.plugin.ActivityAclPluginTest;
import io.meeds.social.activity.schedule.ActivityPublicationPluginTest;
import io.meeds.social.authorization.AuthorizationManagerTest;
import io.meeds.social.category.service.CategoryServiceUnitTest;
import io.meeds.social.category.storage.elasticsearch.CategorySearchConnectorTest;
import io.meeds.social.reaction.listener.ReactionLikeDeletedListenerTest;
import io.meeds.social.reaction.service.ReactionServiceImplTest;
import io.meeds.social.reaction.storage.ReactionStorageTest;
import io.meeds.social.report.listener.ReportActivityListenerTest;
import io.meeds.social.report.processor.ReportActivityProcessorTest;
import io.meeds.social.hidden.service.HiddenApplicationServiceImplTest;
import io.meeds.social.report.service.ActivityReportServiceImplTest;
import io.meeds.social.coediting.service.CoeditingServiceTest;
import io.meeds.social.core.mail.BrandedEmailSenderTest;
import io.meeds.social.publication.service.ContentPublicationServiceTest;
import io.meeds.social.security.service.AccountDeactivationServiceTest;
import io.meeds.social.core.identity.service.AccountKindServiceSpringTest;
import io.meeds.social.core.identity.service.AccountKindServiceTest;
import io.meeds.social.security.service.AccountDeletionServiceTest;
import io.meeds.social.core.identity.service.UserExportServiceTest;
import io.meeds.social.core.identity.service.UserImportServiceTest;
import io.meeds.social.core.plugin.SiteAttachmentPluginTest;
import io.meeds.social.databind.service.DatabindServiceTest;
import io.meeds.social.search.SpaceSearchConnectorTest;
import io.meeds.social.space.administration.service.SpaceAdministrationServiceTest;
import io.meeds.social.space.category.service.SpaceCategoryServiceTest;
import io.meeds.social.space.service.SpaceDirectoryServiceTest;
import io.meeds.social.space.storage.SpaceDirectoryStorageTest;
import io.meeds.social.space.template.plugin.attachment.SpaceTemplateBannerAttachmentPluginTest;
import io.meeds.social.space.template.plugin.databind.SpaceTemplateDatabindPluginTest;
import io.meeds.social.space.template.plugin.translation.SpaceTemplateTranslationPluginTest;
import io.meeds.social.space.template.service.SpaceTemplateServiceTest;
import io.meeds.social.space.template.storage.SpaceTemplateStorageTest;
import io.meeds.social.upgrade.HiddenPositionReindexUpgradePluginTest;
import io.meeds.social.upgrade.HiddenSubFieldReindexUpgradePluginTest;
import io.meeds.social.upgrade.ProfileEmailShownReindexUpgradePluginTest;
import io.meeds.social.upgrade.SpaceNavigationIconUpgradePluginTest;
import io.meeds.social.user.plugin.UserAclPluginTest;
import io.meeds.social.timezone.service.UserTimeZoneServiceTest;
import io.meeds.social.reminder.service.ChangesReminderServiceTest;
import io.meeds.social.navigation.service.UserHomePageServiceTest;
import io.meeds.social.organizationalchart.service.OrganizationalChartSettingServiceTest;
import io.meeds.social.usercard.service.UserCardSettingServiceTest;
import org.exoplatform.social.core.plugin.OrganizationalChartHeaderTranslationPermissionTest;
import io.meeds.social.cms.storage.cache.CachedCMSStorageTest;
import io.meeds.social.translation.storage.cache.CachedTranslationStorageTest;
import io.meeds.social.identity.permission.listener.UserPermissionGroupListenerTest;
import io.meeds.social.identity.permission.listener.UserPermissionMembershipListenerTest;
import io.meeds.social.identity.permission.listener.UserPermissionNestedMembershipListenerTest;
import io.meeds.social.identity.permission.service.UserPermissionServiceTest;
import io.meeds.social.identity.permission.storage.UserPermissionStorageTest;
import io.meeds.social.identity.permission.upgrade.UserPermissionBackfillUpgradePluginTest;
import io.meeds.social.organizationalunit.listener.OrganizationalUnitGroupListenerTest;
import io.meeds.social.organizationalunit.plugin.SocialGroupMembersCountPluginTest;
import io.meeds.social.group.plugin.GroupAclPluginTest;
import io.meeds.social.organizationalunit.service.OrganizationalUnitServiceTest;
import io.meeds.social.organizationalunit.storage.OrganizationalUnitStorageTest;
import io.meeds.social.analytics.CollaborativeActivityDeclarationTest;
import io.meeds.social.search.model.SearchFieldSettingsTest;
import io.meeds.social.search.model.SearchFieldSpaceTest;
import io.meeds.social.search.plugin.SearchFieldHiddenApplicationPluginTest;
import io.meeds.social.welcome.model.WelcomeMessageSettingsTest;
import io.meeds.social.welcome.plugin.WelcomeMessageHiddenApplicationPluginTest;
import io.meeds.social.cms.service.WindowKindServiceTest;
import io.meeds.social.cms.utils.PageContentBlockUtilsTest;
import org.exoplatform.social.core.storage.cache.selector.CacheSelectorTest;
import org.exoplatform.social.core.storage.cache.model.key.SpaceFilterKeyTest;
import io.meeds.social.people.service.PeopleDirectoryFilterServiceTest;
import io.meeds.social.people.service.PeopleDirectoryGroupFilterServiceTest;
import io.meeds.social.people.service.PeopleDirectoryServiceTest;
import io.meeds.social.upgrade.ProfileIndexVisibilityUpgradePluginTest;

@RunWith(Suite.class)
@SuiteClasses({
    SynchronizedUserProfileListenerTest.class,
    UserTimeZoneServiceTest.class,
    ChangesReminderServiceTest.class,
    UserHomePageServiceTest.class,
    OrganizationalChartSettingServiceTest.class,
    PeopleDirectoryServiceTest.class,
    PeopleDirectoryFilterServiceTest.class,
    PeopleDirectoryGroupFilterServiceTest.class,
    ProfilePropertyHoldersReindexTest.class,
    ProfileSearchConnectorDirectoryFilterTest.class,
    ProfileIndexVisibilityUpgradePluginTest.class,
    OrganizationalChartHeaderTranslationPermissionTest.class,
    UserCardSettingServiceTest.class,
    CacheSelectorTest.class,
    CachedTranslationStorageTest.class,
    CachedCMSStorageTest.class,
    MetadataStorageCacheTest.class,
    UnreadMetadataItemListenerTest.class,
    ReactionServiceImplTest.class,
    ActivityReportServiceImplTest.class,
    HiddenApplicationServiceImplTest.class,
    ReportActivityProcessorTest.class,
    ReportActivityListenerTest.class,
    ReactionStorageTest.class,
    ReactionLikeDeletedListenerTest.class,
    GlobalIdTest.class,
    IdentityTest.class,
    ImageUtilsTest.class,
    ActivityResourceBundlePluginTest.class,
    RelationshipTest.class,
    StorageUtilsTest.class,
    CachedActivityStorageTest.class,
    CachedActivityStorageClusterTest.class,
    ActivityIteratorTest.class,
    IdentityResultTest.class,
    SocialUserSearchServiceImplTest.class,
    GettingStartedServiceTest.class,
    ActivityAttachmentPluginTest.class,
    UserProfileComparatorTest.class,
    ActivityIndexingServiceConnectorTest.class,
    ActivitySearchConnectorTest.class,
    SpaceNavigationIconUpgradePluginTest.class,
    HiddenPositionReindexUpgradePluginTest.class,
    HiddenSubFieldReindexUpgradePluginTest.class,
    ProfileEmailShownReindexUpgradePluginTest.class,
    AuthorizationManagerTest.class,
    SpaceAdministrationServiceTest.class,
    SpaceCategoryServiceTest.class,
    SpaceSearchConnectorTest.class,
    SpaceTemplateBannerAttachmentPluginTest.class,
    SpaceTemplateTranslationPluginTest.class,
    SpaceTemplateGroupDecoratorPluginTest.class,
    SpaceGroupDecoratorPluginTest.class,
    SpaceTemplateMembershipListenerTest.class,
    SpaceGroupCacheListenerTest.class,
    UpdateLoginTimeListenerImplTest.class,
    SpaceTemplateDatabindPluginTest.class,
    SpaceTemplateStorageTest.class,
    SpaceTemplateServiceTest.class,
    CategoryServiceUnitTest.class,
    CategorySearchConnectorTest.class,
    CoeditingServiceTest.class,
    SpaceDirectoryServiceTest.class,
    SpaceDirectoryStorageTest.class,
    SpaceServiceMockTest.class,
    GroupSpaceBindingBoundUsersTest.class,
    DatabindServiceTest.class,
    SiteAttachmentPluginTest.class,
    UserExportServiceTest.class,
    UserImportServiceTest.class,
    AccountKindServiceTest.class,
    AccountKindUsersListenerImplUnitTest.class,
    OrganizationIdentityProviderPopulateProfileTest.class,
    AccountKindServiceSpringTest.class,
    UserAclPluginTest.class,
    ContentLinkServiceImplTest.class,
    RemoveProfilePropertyUpgradePlugin.class,
    SpaceInvitationLinkLinkJoinListenerTest.class,
    NavigationConfigurationStorageTest.class,
    NavigationConfigurationAllowUserHomeTest.class,
    NavigationConfigurationSidebarItemsTest.class,
    SpaceTemplateSidebarItemTest.class,
    SpaceInvitationLinkLinkStorageTest.class,
    ContentPublicationServiceTest.class,
    ActivityPublicationPluginTest.class,
    UserPermissionServiceTest.class,
    UserPermissionBackfillUpgradePluginTest.class,
    UserPermissionGroupListenerTest.class,
    UserPermissionNestedMembershipListenerTest.class,
    UserPermissionMembershipListenerTest.class,
    UserPermissionStorageTest.class,
    OrganizationalUnitStorageTest.class,
    OrganizationalUnitServiceTest.class,
    OrganizationalUnitGroupListenerTest.class,
    SocialGroupMembersCountPluginTest.class,
    GroupAclPluginTest.class,
    ContentLinkServiceGetLinkTest.class,
    ActivityAclPluginTest.class,
    PageContentBlockPluginServiceImplTest.class,
    PageUrlResolverServiceImplTest.class,
    PageContentBlockIndexingListenerTest.class,
    PageRemovedIndexingListenerTest.class,
    PageContentIndexingConnectorTest.class,
    PageContentSearchConnectorTest.class,
    PageFavoriteACLPluginTest.class,
    AccountDeactivationServiceTest.class,
    AccountDeletionServiceTest.class,
    BrandedEmailSenderTest.class,
    ShortStreamsTest.class,
    PortableSequenceChangelogCoverageTest.class,
    CollaborativeActivityDeclarationTest.class,
    CachedProfileSettingStorageClusterTest.class,
    ProfileFormFieldServiceTest.class,
    ProfileFormFieldServiceWiringTest.class,
    SpaceFilterKeyTest.class,
    SearchFieldSettingsTest.class,
    SearchFieldSpaceTest.class,
    SearchFieldHiddenApplicationPluginTest.class,
    WelcomeMessageSettingsTest.class,
    WelcomeMessageHiddenApplicationPluginTest.class,
    WindowKindServiceTest.class,
    PageContentBlockUtilsTest.class,
    CachedProfileLabelStorageTest.class
})
public class NoContainerTestSuite {

}
