<!--

  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2026 Meeds Association contact@meeds.io

  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.

  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <v-btn
    v-ripple="false"
    :title="label"
    :aria-label="label"
    :min-width="hovered && restWidth || null"
    :min-height="size"
    :height="size"
    :class="hovered && 'caption white--text grey-lighten1-background px-1' || 'pa-0'"
    class="avatars-see-all-button"
    text
    @mouseenter="showSeeAll"
    @mouseleave="hovered = false"
    @focus="onFocus"
    @blur="hovered = false"
    @click="open">
    <span
      v-if="hovered"
      class="text-body white--text text-center text-no-wrap">
      {{ $t('activity.reactions.seeMore') }}
    </span>
    <!-- The avatars only show who: the button is the one action, so nothing
         inside it takes the keyboard focus or the pointer. The pointer goes
         through them to the button (pointer-events: none), or the browser
         drops the hover and the click that land on their inert links -->
    <div
      v-else
      class="not-clickable-link"
      aria-hidden="true"
      inert>
      <exo-user-avatars-list
        :users="users"
        :default-length="count"
        :icon-size="size"
        :max="max"
        :popover="false"
        margin-left="ml-n5"
        compact />
    </div>
  </v-btn>
</template>
<script>
// The avatars of a list of users, replaced by a "See All" action while the
// pointer or the keyboard focus is on them, as the activity reactions do
export default {
  props: {
    users: {
      type: Array,
      default: () => [],
    },
    count: {
      type: Number,
      default: 0,
    },
    label: {
      type: String,
      default: null,
    },
    max: {
      type: Number,
      default: 3,
    },
    size: {
      type: Number,
      default: 30,
    },
  },
  data: () => ({
    hovered: false,
    restWidth: 0,
  }),
  methods: {
    showSeeAll() {
      // The label keeps the width the avatars had, so the button does not
      // shrink from under the pointer
      this.restWidth = this.$el?.offsetWidth || 0;
      this.hovered = true;
    },
    // The drawer gives the focus back to this button when it closes. A focus
    // the browser does not mark :focus-visible, away from the pointer, is
    // dropped, as Vuetify's v-btn drops its focus after a click, so neither
    // the label nor the focus background stays; a :focus-visible one keeps
    // the label and the skin's focus outline. The focus a mouse press gives
    // is kept: dropping it would hide the label under the pointer, and the
    // browser fires no click once the pressed element left the page.
    onFocus(event) {
      if (this.isKeyboardFocus(event?.target || this.$el)) {
        this.showSeeAll();
      } else if (!this.hovered) {
        this.$el?.blur?.();
      }
    },
    isKeyboardFocus(element) {
      try {
        return element.matches(':focus-visible');
      } catch {
        // A browser without :focus-visible treats every focus as a keyboard one
        return true;
      }
    },
    open() {
      this.hovered = false;
      this.$emit('open');
    },
  },
};
</script>
