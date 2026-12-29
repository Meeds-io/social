<template>
  <div
    v-if="popover && show"
    v-identity-popover="popoverIdentity"
    class="profile-popover user-wrapper text-truncate"
    :class="parentClass">
    <component
      v-if="avatar"
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :aria-label="ariaLabel ? ariaLabel : $t('popover.userAvatar.title',{0:userFullname})"
      :class="componentClass"
      class="flex-nowrap flex-grow-1 d-flex text-truncate container--fluid"
      @click="clickable && $emit('avatar-click', $event)">
      <v-avatar
        :size="size"
        :class="[avatarClass, compact && 'border-white content-box-sizing']"
        class="ma-0 flex-shrink-0">
        <img
          :src="userAvatarUrl"
          class="object-fit-cover ma-auto"
          loading="lazy"
          alt="">
      </v-avatar>
    </component>
    <component
      v-else-if="fullname"
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :class="componentClass"
      class="d-flex align-start text-truncate"
      @click="clickable && $emit('avatar-click', $event)">
      <span
        v-if="userFullname"
        :class="[fullnameStyle, linkStyle && 'primary--text' || '', textStyle && 'text-color' || '']"
        class="text-truncate my-auto">
        {{ userFullname }}
        <span
          v-if="showStatusIcon"
          :title="statusIconTitle"
          class="muted font-weight-regular">
          <v-icon
            class="primary--text mb-1"
            small>
            {{ statusIcon }}
          </v-icon>
        </span>
        <span v-if="isExternal" class="muted font-weight-regular">{{ externalTag }} </span>
        <span v-if="accountKind" class="accountKindFlagClass muted font-weight-regular">{{ accountKindTag }} </span>
      </span>
      <span v-if="$slots.subTitle" class="text-subtitle text-truncate my-auto text-left">
        <slot name="subTitle"></slot>
      </span>
      <span v-else-if="displayPrimaryProperty" class="text-subtitle text-truncate my-auto text-left">
        {{ primaryProperty }}
      </span>
    </component>
    <component
      v-else
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :aria-label="ariaLabel ? ariaLabel : $t('popover.userAvatar.title',{0:userFullname})"
      :class="componentClass"
      class="d-flex flex-nowrap flex-grow-1 text-truncate container--fluid"
      @click="clickable && $emit('avatar-click', $event)">
      <v-avatar
        :size="size"
        :class="avatarClass"
        class="ma-0">
        <img
          :src="userAvatarUrl"
          class="object-fit-cover ma-auto"
          loading="lazy"
          alt="">
      </v-avatar>
      <div v-if="userFullname || $slots.subTitle" class="ms-2 my-auto overflow-hidden">
        <p
          v-if="userFullname"
          :class="[fullnameStyle, linkStyle && 'primary--text' || '', textStyle && 'text-color' || '']"
          class="text-truncate text-left mb-0">
          {{ userFullname }}
          <span
            v-if="showStatusIcon"
            :title="statusIconTitle"
            class="muted font-weight-regular">
            <v-icon
              class="primary--text mb-1"
              small>
              {{ statusIcon }}
            </v-icon>
          </span>
          <span v-if="isExternal" class="muted font-weight-regular">{{ externalTag }} </span>
          <span v-if="accountKind" class="accountKindFlagClass muted font-weight-regular">{{ accountKindTag }} </span>
        </p>
        <p v-if="$slots.subTitle" class="text-subtitle text-truncate text-left mb-0">
          <slot name="subTitle"></slot>
        </p>
        <p v-else-if="displayPrimaryProperty" class="text-subtitle text-truncate text-left mb-0">
          {{ primaryProperty }}
        </p>
      </div>
      <template v-if="$slots.actions">
        <slot name="actions"></slot>
      </template>
    </component>
  </div>
  <div
    v-else-if="show"
    class="profile-popover user-wrapper text-truncate"
    :class="parentClass">
    <component
      v-if="avatar"
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :aria-label="ariaLabel ? ariaLabel : $t('popover.userAvatar.title',{0:userFullname})"
      :class="componentClass"
      class="flex-nowrap flex-grow-1 d-flex text-truncate container--fluid"
      @click="clickable && $emit('avatar-click', $event)">
      <v-avatar
        :size="size"
        :class="[avatarClass, compact && 'border-white content-box-sizing']"
        class="ma-0 flex-shrink-0">
        <img
          :src="userAvatarUrl"
          class="object-fit-cover ma-auto"
          loading="lazy"
          alt="">
      </v-avatar>
    </component>
    <component
      v-else-if="fullname"
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :class="componentClass"
      class="d-flex align-start text-truncate"
      @click="clickable && $emit('avatar-click', $event)">
      <span
        v-if="userFullname"
        :class="[fullnameStyle, linkStyle && 'primary--text' || '', textStyle && 'text-color' || '']"
        class="text-truncate my-auto">
        {{ userFullname }}
        <span
          v-if="showStatusIcon"
          :title="statusIconTitle"
          class="muted font-weight-regular">
          <v-icon
            class="primary--text mb-1"
            small>
            {{ statusIcon }}
          </v-icon>
        </span>
        <span v-if="isExternal" class="muted font-weight-regular">{{ externalTag }} </span>
        <span v-if="accountKind" class="accountKindFlagClass muted font-weight-regular">{{ accountKindTag }} </span>
      </span>
      <span v-if="$slots.subTitle" class="text-subtitle text-truncate my-auto text-left">
        <slot name="subTitle"></slot>
      </span>
      <span v-else-if="displayPrimaryProperty" class="text-subtitle text-truncate my-auto text-left">
        {{ primaryProperty }}
      </span>
    </component>
    <component
      v-else
      :is="clickable && 'v-btn' || 'a'"
      :id="id"
      :fab="clickable"
      :depressed="clickable"
      :href="profileUrl"
      :aria-label="ariaLabel ? ariaLabel : $t('popover.userAvatar.title',{0:userFullname})"
      :class="componentClass"
      class="d-flex flex-nowrap flex-grow-1 text-truncate container--fluid"
      @click="clickable && $emit('avatar-click', $event)">
      <v-badge
        :color="userStatusColor"
        :value="!!userStatusColor"
        :aria-label="userStatusAriaLabel"
        class="my-auto mx-0 pa-0"
        content=""
        offset-x="11"
        offset-y="12"
        width="12"
        height="12"
        bordered
        bottom
        overlap
        dot>
        <v-avatar
          :size="size"
          :class="[avatarClass, compact && 'border-white content-box-sizing']"
          class="ma-0">
          <img
            :src="userAvatarUrl"
            class="object-fit-cover ma-auto"
            loading="lazy"
            alt="">
        </v-avatar>
      </v-badge>
      <div v-if="userFullname || $slots.subTitle" class="ms-2 overflow-hidden">
        <p
          v-if="userFullname"
          :class="[fullnameStyle, linkStyle && 'primary--text' || '', textStyle && 'text-color' || '']"
          class="text-truncate text-left mb-0">
          {{ userFullname }}
          <span
            v-if="showStatusIcon"
            :title="statusIconTitle"
            class="muted font-weight-regular">
            <v-icon
              class="primary--text mb-1"
              small>
              {{ statusIcon }}
            </v-icon>
          </span>
          <span v-if="isExternal" class="muted font-weight-regular">{{ externalTag }} </span>
          <span v-if="accountKind" class="accountKindFlagClass muted font-weight-regular">{{ accountKindTag }} </span>
        </p>
        <p v-if="$slots.subTitle" class="text-subtitle text-truncate text-left mb-0">
          <slot name="subTitle"></slot>
        </p>
        <p v-else-if="displayPrimaryProperty" class="text-subtitle text-truncate text-left mb-0">
          {{ primaryProperty }}
        </p>
      </div>
      <template v-if="$slots.actions">
        <slot name="actions"></slot>
      </template>
    </component>
  </div>
</template>

<script>
const randomMax = 10000;

export default {
  props: {
    identity: {
      type: Object,
      default: () => null,
    },
    clickable: {
      type: Boolean,
      default: () => false,
    },
    profileId: {
      type: String,
      default: () => null,
    },
    avatarUrl: {
      type: String,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
    avatar: {
      type: Boolean,
      default: () => false,
    },
    fullname: {
      type: Boolean,
      default: () => false,
    },
    boldTitle: {
      type: Boolean,
      default: () => false,
    },
    linkStyle: {
      type: Boolean,
      default: () => false,
    },
    textStyle: {
      type: Boolean,
      default: () => false,
    },
    smallFontSize: {
      type: Boolean,
      default: () => false,
    },
    alignTop: {
      type: Boolean,
      default: () => false,
    },
    popover: {
      type: Boolean,
      default: () => true,
    },
    popoverLeftPosition: {
      type: Boolean,
      default: () => false,
    },
    url: {
      type: Boolean,
      default: () => true,
    },
    size: {
      type: Number,
      // eslint-disable-next-line no-magic-numbers
      default: () => 37,
    },
    extraClass: {
      type: String,
      default: () => '',
    },
    usernameClass: {
      type: String,
      default: () => '',
    },
    avatarClass: {
      type: String,
      default: () => '',
    },
    marginLeft: {
      type: String,
      default: () => '',
    },
    offsetX: {
      type: Boolean,
      default: () => false,
    },
    offsetY: {
      type: Boolean,
      default: () => true,
    },
    compact: {
      type: Boolean,
      default: () => false,
    },
    allowAnimation: {
      type: Boolean,
      default: () => false,
    },
    showDisabledUser: {
      type: Boolean,
      default: () => true
    },
    displayPrimaryProperty: {
      type: Boolean,
      default: false
    },
    ariaLabel: {
      type: String,
      default: () => '',
    },
    userStatus: {
      type: Object,
      default: null
    }
  },
  data() {
    return {
      id: `userAvatar${parseInt(Math.random() * randomMax)
        .toString()
        .toString()}`,
      retrievedIdentity: null,
      showAnimation: false
    };
  },
  computed: {
    userStatusColor() {
      return this.userStatus?.color;
    },
    userStatusAriaLabel() {
      return this.userStatus?.ariaLabel;
    },
    show() {
      return this.showDisabledUser || this.enabled;
    },
    userIdentity() {
      return this.retrievedIdentity || (this.identity && JSON.parse(JSON.stringify(this.identity)));
    },
    identityId() {
      return this.userIdentity?.id;
    },
    username() {
      return this.userIdentity?.username ||  this.userIdentity?.userName || this.profileId;
    },
    enabled() {
      return this.userIdentity?.enabled || this.identity?.dataEntity?.enabled;
    },
    deleted() {
      return this.userIdentity?.deleted === true || this.userIdentity?.deleted === 'true';
    },
    showStatusIcon() {
      return this.deleted || !this.enabled;
    },
    statusIcon() {
      return this.deleted && 'fas fa-users-slash' || 'fas fa-user-slash';
    },
    statusIconTitle() {
      return this.deleted && this.$t('label.deleted') || this.$t('label.disabled');
    },
    userFullname() {
      return this.userIdentity?.fullname || this.name;
    },
    primaryProperty() {
      return this.userIdentity?.primaryProperty;
    },
    displayedEmail() {
      return this.userIdentity?.displayedEmail;
    },
    displayedPhone() {
      return this.userIdentity?.displayedPhone;
    },
    userAvatarUrl() {
      if (this.deleted) {
        return `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/users/default-image/avatar`;
      }
      return this.enabled ? (this.userIdentity.avatar || this.avatarUrl || `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/users/${this.username || this.profileId}/avatar`) : (this.avatarUrl  || `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/users/default-image/avatar`);
    },
    profileUrl() {
      if (this.url && !this.clickable && this.username) {
        return `${eXo.env.portal.context}/${eXo.env.portal.metaPortalName}/profile/${this.username}`;
      } else {
        return null;
      }
    },
    isExternal() {
      return this.userIdentity?.external === 'true' || this.userIdentity?.external === true;
    },
    externalTag() {
      return `( ${this.$t('userAvatar.external.label')} )`;
    },
    accountKind() {
      return this.userIdentity?.accountKind || null;
    },
    accountKindTag() {
      return `( ${this.$t(`accountKind.label.${this.accountKind}`)} )`;
    },
    fullnameStyle() {
      return `${this.boldTitle && 'font-weight-bold ' || ''}${this.smallFontSize && 'caption ' || ''}`;
    },
    itemsAlignStyle() {
      return `${this.alignTop && 'align-start' || 'align-center'}`;
    },
    parentClass() {
      return `${this.avatar && `${this.extraClass} flex-shrink-0 mx-1` || this.extraClass || ''} ${this.marginLeft}`;
    },
    isMobile() {
      return this.$vuetify.breakpoint.name === 'xs' || this.$vuetify.breakpoint.name === 'sm';
    },
    isCurrentUser() {
      return eXo.env.portal.userName !== this.username;
    },
    params() {
      return {
        identityType: 'USER_PROFILE',
        identityId: this.username,
      };
    },
    popoverIdentity() {
      return {
        id: this.identityId,
        username: this.username,
        enabled: this.enabled,
        deleted: this.deleted,       
        fullName: this.userFullname,
        primaryProperty: this.primaryProperty,
        avatar: this.userAvatarUrl,
        external: this.isExternal,
        accountKind: this.accountKind,
        displayedEmail: this.displayedEmail,
        displayedPhone: this.displayedPhone,
        allowAnimation: this.compact && this.allowAnimation,
      };
    },
    componentClass() {
      return `${this.clickable && 'width-auto height-auto' || ''} ${this.fullname ? '' : (!this.avatar && this.itemsAlignStyle || '')}`;
    },
    mustRetrieveIdentity() {
      return !this.identity
          || !this.identityId
          || !this.username
          || (!this.userFullname && this.fullname)
          || (!Object.hasOwn(this.identity, 'avatar') && this.avatar)
          || (!Object.hasOwn(this.identity, 'enabled') && (!this.identity?.dataEntity || !Object.hasOwn(this.identity.dataEntity, 'enabled')))
          || !Object.hasOwn(this.identity, 'deleted')
          || !Object.hasOwn(this.identity, 'primaryProperty')
          || (!Object.hasOwn(this.identity, 'external') && !Object.hasOwn(this.identity, 'isInternal'));
    },
  },
  created() {
    this.retrieveIdentity();
  },
  watch: {
    identity(newVal, oldVal) {
      if (!newVal
          || !oldVal
          || JSON.stringify(newVal) !== JSON.stringify(oldVal)) {
        this.retrievedIdentity = null;
        this.retrieveIdentity();
      }
    },
    profileId() {
      // A list reusing this avatar for another user changes only the profile id:
      // the user retrieved for the previous one would otherwise stay displayed.
      this.retrievedIdentity = null;
      this.retrieveIdentity();
    },
  },
  methods: {
    retrieveIdentity() {
      const username = this.username;
      if (username && this.mustRetrieveIdentity) {
        this.$userService.getSharedUser(username, 'settings')
          .then(user => {
            // The answer for a user this avatar no longer shows is dropped.
            if (username === this.username) {
              this.retrievedIdentity = user && JSON.parse(JSON.stringify(user));
            }
          });
      }
    },
  },
};
</script>
