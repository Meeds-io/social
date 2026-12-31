const path = require('path');
const ESLintPlugin = require('eslint-webpack-plugin');
const { VueLoaderPlugin } = require('vue-loader')

let config = {
  context: path.resolve(__dirname, '.'),
  // set the entry point of the application
  // can use multiple entry
  plugins: [
    new ESLintPlugin({
      files: [
        './src/main/webapp/vue-apps/*.js',
        './src/main/webapp/vue-apps/*.vue',
        './src/main/webapp/vue-apps/**/*.js',
        './src/main/webapp/vue-apps/**/*.vue',
      ],
    }),
    new VueLoaderPlugin()
  ],
  entry: {
    animationComponents: './src/main/webapp/vue-apps/animations/main.js',
    applicationToolbarComponent: './src/main/webapp/vue-apps/application-toolbar/main.js',
    coediting: './src/main/webapp/vue-apps/coediting/main.js',
    commonVueComponents: './src/main/webapp/vue-apps/common/main.js',
    categoryManagement: './src/main/webapp/vue-apps/category-management/main.js',
    categoryVueComponents: './src/main/webapp/vue-apps/category-components/main.js',
    fontIcons: './src/main/webapp/vue-apps/common-font-icon/main.js',
    login: './src/main/webapp/vue-apps/login/main.js',
    forgotPassword: './src/main/webapp/vue-apps/login-forgot-password/main.js',
    accountDeactivated: './src/main/webapp/vue-apps/login-account-deactivated/main.js',
    internalOnboarding: './src/main/webapp/vue-apps/login-internal-onboarding/main.js',
    externalOnboarding: './src/main/webapp/vue-apps/login-external-onboarding/main.js',
    register: './src/main/webapp/vue-apps/user-register/main.js',
    registerOnboarding: './src/main/webapp/vue-apps/user-register-onboarding/main.js',
    spacesAdministration: './src/main/webapp/vue-apps/space-administration/main.js',
    sidebar: './src/main/webapp/vue-apps/sidebar/main.js',
    topBarNotification: './src/main/webapp/vue-apps/notification-top-bar/main.js',
    gettingStarted: './src/main/webapp/vue-apps/getting-started/main.js',
    externalSpacesList: './src/main/webapp/vue-apps/external-spaces-list/main.js',
    spacesListComponents: './src/main/webapp/vue-apps/spaces-list-components/main.js',
    spacesList: './src/main/webapp/vue-apps/spaces-list/main.js',
    spacesOverview: './src/main/webapp/vue-apps/spaces-overview/main.js',
    spaceTemplateManagement: './src/main/webapp/vue-apps/space-templates-management/main.js',
    suggestions: './src/main/webapp/vue-apps/suggestions-people-space/main.js',
    peopleListComponents: './src/main/webapp/vue-apps/people-list/main-components.js',
    peopleList: './src/main/webapp/vue-apps/people-list/main.js',
    peopleOverview: './src/main/webapp/vue-apps/people-overview/main.js',
    profileHeader: './src/main/webapp/vue-apps/profile-header/main.js',
    profileAboutMe: './src/main/webapp/vue-apps/profile-about-me/main.js',
    profileContactInformation: './src/main/webapp/vue-apps/profile-contact-information/main.js',
    profileWorkExperience: './src/main/webapp/vue-apps/profile-work-experience/main.js',
    userSettingLanguage: './src/main/webapp/vue-apps/user-setting-language/main.js',
    userSettingHiddenApplications: './src/main/webapp/vue-apps/user-setting-hidden-applications/main.js',
    userSettingNotifications: './src/main/webapp/vue-apps/notification-user-settings/main.js',
    userSettingSecurity: './src/main/webapp/vue-apps/user-setting-security/main.js',
    spaceInfos: './src/main/webapp/vue-apps/space-infos-app/main.js',
    whoIsOnline: './src/main/webapp/vue-apps/who-is-online-app/main.js',
    pageNotFound: './src/main/webapp/vue-apps/page-not-found/main.js',
    spaceAccess: './src/main/webapp/vue-apps/space-access/main.js',
    spaceBanner: './src/main/webapp/vue-apps/space-banner/main.js',
    spaceWidgetDescription: './src/main/webapp/vue-apps/space-widget-description/main.js',
    spaceWidgetManagers: './src/main/webapp/vue-apps/space-widget-managers/main.js',
    spaceWidgetMembers: './src/main/webapp/vue-apps/space-widget-members/main.js',
    spaceManagers: './src/main/webapp/vue-apps/space-widget-managers/main.js',
    spaceMembers: './src/main/webapp/vue-apps/space-members/main.js',
    spaceSettings: './src/main/webapp/vue-apps/space-settings/main.js',
    spaceInvitation: './src/main/webapp/vue-apps/space-invitation/main.js',
    spaceForm: './src/main/webapp/vue-apps/space-form/main.js',
    idmUsersManagement: './src/main/webapp/vue-apps/idm-users-management/main.js',
    idmGroupsManagement: './src/main/webapp/vue-apps/idm-groups-management/main.js',
    idmMembershipTypesManagement: './src/main/webapp/vue-apps/idm-membership-types-management/main.js',
    searchApplication: './src/main/webapp/vue-apps/search/main.js',
    peopleSearchResultCard: './src/main/webapp/vue-apps/search-people/main.js',
    spaceSearchResultCard: './src/main/webapp/vue-apps/search-space/main.js',
    activitySearchResultCard: './src/main/webapp/vue-apps/search-activity/main.js',
    pageSearchResultCard: './src/main/webapp/vue-apps/search-page/main.js',
    activityReactions: './src/main/webapp/vue-apps/activity-reactions/main.js',
    activityStream: './src/main/webapp/vue-apps/activity-stream/main.js',
    topBarLogo: './src/main/webapp/vue-apps/top-bar-logo/main.js',
    topBarFavorites: './src/main/webapp/vue-apps/top-bar-favorites/main.js',
    popover: './src/main/webapp/vue-apps/popover/main.js',
    versionHistoryDrawer: './src/main/webapp/vue-apps/version-history-drawer/main.js',
    topBarMenu: './src/main/webapp/vue-apps/top-bar-menu/main.js',
    topBarLogin: './src/main/webapp/vue-apps/top-bar-login/main.js',
    topBarPreview: './src/main/webapp/vue-apps/top-bar-preview/main.js',
    topBarPublishSite: './src/main/webapp/vue-apps/top-bar-publish-site/main.js',
    profileSettings: './src/main/webapp/vue-apps/profile-settings/main.js',
    generalSettings: './src/main/webapp/vue-apps/general-settings/main.js',
    imageCropper: './src/main/webapp/vue-apps/component-image-crop/main.js',
    translationField: './src/main/webapp/vue-apps/component-translation-field/main.js',
    notificationAdministration: './src/main/webapp/vue-apps/notification-administration/main.js',
    notificationExtensions: './src/main/webapp/vue-apps/notification-extensions/main.js',
    attachImage: './src/main/webapp/vue-apps/attach-image/main.js',
    stylingUtils: './src/main/webapp/vue-apps/styling-utils/main.js',
    stylingInputs: './src/main/webapp/vue-apps/styling-inputs/main.js',
    attachmentsPreview: './src/main/webapp/vue-apps/attachments-preview/main.js',
    verticalMenu: './src/main/webapp/vue-apps/vertical-menu/main.js',
    siteDetails: './src/main/webapp/vue-apps/site-details/main.js',
    breadcrumb: './src/main/webapp/vue-apps/breadcrumb/main.js',
    complementaryFilter: './src/main/webapp/vue-apps/complementary-filter/main.js',
    organizationalChart: './src/main/webapp/vue-apps/organizational-chart/main.js',
    organizationalChartExtension: './src/main/webapp/vue-apps/organizational-chart/extensions/main.js',
    simpleStorage: './src/main/webapp/vue-apps/simple-storage/main.js',
    admins: './src/main/webapp/vue-apps/platformAdminsWidget/main.js',
    platformUsers: './src/main/webapp/vue-apps/platformUsersWidget/main.js',
    myOrganizationalUnits: './src/main/webapp/vue-apps/my-organizational-units/main.js',
    platformAccess: './src/main/webapp/vue-apps/platform-access/main.js',
    platformName: './src/main/webapp/vue-apps/platform-name/main.js',
    platformLogo: './src/main/webapp/vue-apps/platform-logo/main.js',
    sidebarLogin: './src/main/webapp/vue-apps/sidebar-login/main.js',
    loginForm: './src/main/webapp/vue-apps/login-form/main.js',
    contentLink: './src/main/webapp/vue-apps/content-link/main.js',
    spaceCreation: './src/main/webapp/vue-apps/space-creation/main.js',
    parentSpaceListing: './src/main/webapp/vue-apps/space-parent-listing/main.js',
    subspacesList: './src/main/webapp/vue-apps/subspaces-list/main.js',
    welcomeMessage: './src/main/webapp/vue-apps/welcome-message/main.js',
    searchField: './src/main/webapp/vue-apps/search-field/main.js',
    emojiPicker: './src/main/webapp/vue-apps/emoji-picker/main.js',
    userStatusPopup: './src/main/webapp/vue-apps/user-status-popup/main.js',
    spaceMembersDrawer: './src/main/webapp/vue-apps/space-members-drawer/main.js',
    spacePendingDrawer: './src/main/webapp/vue-apps/space-pending-drawer/main.js',
    profilePropertiesExtensions: './src/main/webapp/vue-apps/profile-settings/extensions/main.js',
    profileFormFields: './src/main/webapp/vue-apps/profile-form-fields/main.js',
  },
  module: {
    rules: [
      {
        test: /\.js$/,
        exclude: /node_modules/,
        use: [
          'babel-loader',
        ]
      },
      {
        test: /\.vue$/,
        use: [
          'vue-loader',
        ]
      },
      {
        test: /\.scss$/,
        use: [
          'vue-style-loader',
          'css-loader',
          'sass-loader'
        ]
      }
    ]
  }
};

module.exports = config;
