<!--
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2024 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->
<template>
  <v-hover v-slot="{ hover }">
    <v-card
      :class="hover && 'elevation-2'"
      :height="cardHeight"
      :width="$attrs.width"
      :min-width="$attrs.minWidth"
      class="d-flex flex-column application-border-radius border-color socialUserCard position-relative"
      outlined>
      <v-card
        :min-height="bannerHeight"
        :max-height="bannerHeight"
        min-width="100%"
        max-width="100%"
        class="overflow-hidden application-border-radius-top no-border-bottom-right-radius no-border-bottom-left-radius position-relative d-flex justify-center"
        flat>
        <img
          :src="bannerUrl"
          alt=""
          style="max-width: 1000%; min-width: 100%; max-height: 100%; min-height: 100%;"
          class="position-absolute"
          height="100%"
          width="auto">
      </v-card>
      <v-card
        :min-height="avatarSize"
        :max-height="avatarSize"
        min-width="100%"
        max-width="100%"
        class="d-flex mt-n9 pt-2px px-2"
        flat>
        <v-card
          :min-width="avatarSize"
          :max-width="avatarSize"
          :min-height="avatarSize"
          :max-height="avatarSize"
          class="overflow-hidden d-flex border-radius-circle align-center justify-center"
          flat>
          <img
            :src="`${avatarUrl}&size=65x65`"
            alt=""
            style="max-width: 1000%; max-height: 100%;"
            height="100%"
            width="auto"
            class="overflow-hidden border-radius">
        </v-card>
        <div class="d-flex flex-grow-1 align-center flex-shrink-1 ps-1 pt-4">
          <people-user-card-roles
            :user="user"
            class="mt-4" />
        </div>
      </v-card>
      <div class="font-weight-bold overflow-hidden text-truncate-2 justify-center px-2 mt-4 max-height-2lh">
        <a
          :href="profileUrl"
          :title="fullName"
          class="socialUserCardLink stretched-link text-color text-decoration-none application-border-radius">
          {{ fullName }}
          <span
            v-if="externalUser"
            class="grey--text">
            {{ $t('peopleList.label.external') }}
          </span>
          <span
            v-if="accountKind"
            class="accountKindFlagClass grey--text">
            ({{ $t(`accountKind.label.${accountKind}`) }})
          </span>
        </a>
      </div>
      <div class="userFieldsArea px-2">
        <div
          v-if="firstField?.length"
          :title="firstField"
          class="text-truncate mt-1">
          {{ firstField }}
        </div>
        <div
          v-if="secondField?.length"
          :title="secondField"
          class="text-subtitle text-truncate mt-1">
          {{ secondField }}
        </div>
        <div
          v-if="thirdField?.length"
          :title="thirdField"
          class="text-subtitle text-truncate mt-1">
          {{ thirdField }}
        </div>
      </div>
      <div class="socialUserCardActions d-flex full-width position-absolute b-0 mb-1 px-1">
        <div class="me-auto stretched-link-above">
          <v-btn
            v-for="extension in filteredUserNavigationExtensions"
            :key="extension.id"
            :title="extension.title || $t(extension.titleKey)"
            :aria-label="extension.title || $t(extension.titleKey)"
            icon
            @touchstart.stop="0"
            @touchend.stop="0"
            @mousedown.stop="0"
            @mouseup.stop="0"
            @click.stop.prevent="extension.click(user)">
            <v-card
              class="d-flex align-center justify-center transparent"
              height="25"
              width="25"
              flat>
              <v-icon size="20">
                {{ extension.class }}
              </v-icon>
            </v-card>
          </v-btn>
        </div>
        <div
          v-if="!isSameUser"
          class="ms-auto d-flex stretched-link-above">
          <span
            v-for="extension in filteredProfileActionExtensions"
            :key="extension.id">
            <component
              v-if="extension.vueComponent"
              :is="extension.vueComponent"
              :user="user"
              :space-id="spaceId"
              :preferences="preferences"
              compact-display />
            <v-btn
              v-else-if="extension?.isLink"
              :href="extension.href(user?.dataEntity || user)"
              :aria-label="$t(extension.titleKey)"
              :title="extension.title || $t(extension.titleKey)"
              icon>
              <v-icon>{{ extension.icon }}</v-icon>
            </v-btn>
            <v-btn
              v-else-if="!extension.init"
              :aria-label="extension.title || $t(extension.titleKey)"
              icon
              @touchstart.stop="0"
              @touchend.stop="0"
              @mousedown.stop="0"
              @mouseup.stop="0"
              @click.stop.prevent="extension.click(user)">
              <v-icon
                :title="extension.title || $t(extension.titleKey)"
                size="20">
                {{ extension.class }}
              </v-icon>
            </v-btn>
            <span
              v-else
              :class="`${extension.appClass} ${extension.typeClass}`"
              :ref="extension.id">
            </span>
          </span>
        </div>
        <people-user-menu
          v-if="spaceId"
          :user="user"
          :space-id="spaceId"
          :space-members-extensions="spaceMembersExtensions"
          :bottom-menu="$root.isMobile"
          display-menu-button
          dark />
      </div>
    </v-card>
  </v-hover>
</template>
<script>
export default {
  props: {
    user: {
      type: Object,
      default: null
    },
    spaceId: {
      type: String,
      default: null
    },
    profileActionExtensions: {
      type: Array,
      default: () => []
    },
    spaceMembersExtensions: {
      type: Array,
      default: () => []
    },
    userNavigationExtensions: {
      type: Array,
      default: () => []
    },
    ignoredNavigationExtensions: {
      type: Array,
      default: () => []
    },
    compactDisplay: {
      type: Boolean,
      default: false
    },
    preferences: {
      type: Object,
      default: null
    },
  },
  data: () => ({
    cardHeight: 254,
    avatarSize: 65,
    bannerHeight: 50,
    menu: false,
  }),
  computed: {
    filteredSpaceMembersExtensions() {
      return this.spaceId && this.spaceMembersExtensions?.filter?.(extension => extension.enabled(this.user)) || [];
    },
    filteredUserNavigationExtensions() {
      return this.userNavigationExtensions.filter(extension => extension.enabled(this.user)
        && !this.ignoredNavigationExtensions.includes(extension?.id));
    },
    filteredProfileActionExtensions() {
      // isCard=true: an extension that opts out of card surfaces reads the third argument.
      // spaceId stays unforwarded as it always was — the space-scoped actions belong to the menu.
      return this.profileActionExtensions.filter(extension => extension.enabled(this.user?.dataEntity || this.user, null, true));
    },
    fieldsToDisplay() {
      return this.user?.properties?.filter(property => Object.values(this.preferences).includes(property.propertyName));
    },
    isSameUser() {
      return this.user?.username === eXo?.env?.portal?.userName;
    },
    firstField() {
      if (this.preferences) {
        const firstFieldProperty = this.fieldsToDisplay?.filter(property => property.propertyName === this.preferences.firstField)[0];
        return this.propertyDisplayValue(firstFieldProperty);
      } else {
        return this.user?.primaryProperty;
      }
    },
    secondField() {
      if (this.preferences) {
        const secondFieldProperty = this.fieldsToDisplay?.filter(property => property.propertyName === this.preferences.secondField)[0];
        return this.propertyDisplayValue(secondFieldProperty);
      } else {
        return this.user?.secondaryProperty;
      }
    },
    thirdField() {
      if (this.preferences) {
        const thirdFieldProperty = this.fieldsToDisplay?.filter(property => property.propertyName === this.preferences.thirdField)[0];
        return this.propertyDisplayValue(thirdFieldProperty);
      } else {
        return this.user?.tertiaryProperty;
      }
    },
    bannerUrl() {
      return this.user?.banner;
    },
    avatarUrl() {
      return this.user?.avatar;
    },
    fullName() {
      return this.user?.fullname;
    },
    enabled() {
      return this.user?.enabled;
    },
    externalUser() {
      return this.user?.external === 'true' || this.user?.dataEntity?.external === 'true';
    },
    accountKind() {
      return this.user?.accountKind || this.user?.dataEntity?.accountKind || null;
    },
    profileUrl() {
      return `${eXo.env.portal.context}/${eXo.env.portal.metaPortalName}/profile/${this.user?.username}`;
    },
    isManager() {
      return this.user?.isManager;
    },
    isRedactor() {
      return this.user?.isSpaceRedactor;
    },
    isPublisher() {
      return this.user?.isSpacePublisher;
    },
    isGroupBound() {
      return this.user?.isGroupBound;
    }
  },
  created() {
    document.addEventListener('mousedown',  this.closeMenu);
  },
  mounted() {
    this.initExtensions();
  },
  methods: {
    initExtensions() {
      this.filteredProfileActionExtensions.forEach((extension) => {
        if (extension.init) {
          let container = this.$refs[extension.id];
          if (container && container.length > 0) {
            container = container[0];
            extension.init(container, this.user.username, {isCard: true});
          }
        }
      });
    },
    propertyOption(fieldProperty) {
      return fieldProperty.dropdownList
        ? fieldProperty.propertyOptions?.find(option => `${option.id}` === `${fieldProperty.value}`)
        : null;
    },
    propertyDisplayValue(fieldProperty) {
      return this.propertyOption(fieldProperty)?.translatedValue ?? this.propertyOption(fieldProperty)?.value ?? fieldProperty.value;
    }
  }
};
</script>
