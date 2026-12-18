<!--
This file is part of the Meeds project (https://meeds.io/).

Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io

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
  <div class="spaceFilter d-flex flex-row">
    <v-menu
      v-if="initialized"
      v-model="menu"
      role="none"
      :close-on-content-click="false"
      attach
      offset-y>
      <template #activator="{ on, attrs }">
        <v-chip
          ref="menuActivator"
          outlined
          :aria-label="$t('search.space.filter.label')"
          tabindex="0"
          class="text-body text-header-color mx-1"
          v-bind="attrs"
          aria-haspopup="dialog"
          v-on="on"
          @keydown.enter.prevent="on.click"
          @keydown.space.prevent="on.click">
          <v-icon
            size="16"
            class="pe-2"
            aria-hidden="true">
            fas fa-layer-group
          </v-icon>
          <span class="me-2">{{ $t('search.space.filter.label') }}</span>
          <i class="fas fa-chevron-down" aria-hidden="true"></i>
        </v-chip>
      </template>
      <!-- a panel of fields, not a menu: Tab moves through it, Escape or leaving it with Tab closes it -->
      <v-card
        ref="spaceFilterPanel"
        :aria-label="$t('search.space.filter.label')"
        role="dialog"
        class="d-flex flex-column border-box-sizing pa-4"
        @keydown.esc.stop="closeToChip"
        @mousedown="startPressInPanel"
        @focusout="closeWhenFocusLeaves">
        <v-radio-group
          v-model="choice"
          class="mt-0 pt-0 mb-1"
          @keydown.native="moveChoice">
          <v-radio
            value="any"
            class="mx-0">
            <template #label>
              <span>{{ $t('search.space.filter.any.option.label') }}</span>
            </template>
          </v-radio>
          <v-radio
            value="space"
            class="mx-0">
            <template #label>
              <span>{{ $t('search.space.filter.one.option.label') }}</span>
            </template>
          </v-radio>
        </v-radio-group>
        <exo-identity-suggester
          v-if="choice === 'space'"
          v-model="space"
          ref="spacesSuggester"
          :include-users="false"
          :labels="spaceSuggesterLabels"
          autofocus
          name="spacesSuggester"
          class="user-suggester mt-n2"
          include-spaces />
        <search-selected-space-item
          v-for="space in selectedSpaceItems"
          class="mb-2"
          :key="space.id"
          :space="space"
          @delete-selected-space="deleteSpace" />
      </v-card>
    </v-menu>
    <div v-if="hiddenSpaces" class="selectedSpaces">
      <search-selected-space-item
        :space="{displayName: $t('search.space.filter.hidden')}"
        @delete-selected-space="removeHiddenSpaces" />
    </div>
    <div v-else-if="this.selectedSpaces.length" class="selectedSpaces">
      <search-selected-space-item
        v-for="space in selectedSpaceItems"
        :key="space.id"
        :space="space"
        @delete-selected-space="deleteSpace" />
    </div>
  </div>
</template>
<script>

export default {
  props: {
    // Whether the space of the page is left out when no space is selected
    ignoreCurrentSpace: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      menu: false,
      textInput: '',
      choice: 'any',
      space: [],
      selectedSpaces: [],
      // Whether the search is limited to spaces that can't be shown to the user only
      hiddenSpaces: false,
      initialized: false,
      pressInPanel: false,
    };
  },
  computed: {
    spaceSuggesterLabels() {
      return {
        placeholder: this.$t('activity.composer.audience.placeholder'),
        noDataLabel: this.$t('activity.composer.audience.noDataLabel'),
      };
    },
    selectedSpaceItems() {
      return this.selectedSpaces.map(item => {
        item.avatarUrl = item?.profile?.avatarUrl || item.avatarUrl;
        return item;
      });
    },
  },
  watch: {
    choice() {
      // a click on a radio's own input checks it, then the browser unchecks it again because Vuetify cancels
      // that click: once the click is handled, the checked state that screen readers announce follows the choice
      window.setTimeout(this.syncCheckedOption);
    },
    space() {
      if (!this.space) {
        this.$nextTick(this.$refs.spacesSuggester.$refs.selectAutoComplete.deleteCurrentItem);
        return;
      }
      const found = this.selectedSpaces?.find(item => {
        return item.spaceId === this.space.spaceId;
      });
      if (!found) {
        this.selectedSpaces.push(this.space);
        document.dispatchEvent(new CustomEvent('search-by-space', {
          detail: this.space.spaceId
        }));
      }
      this.space = null;
    },
    selectedSpaces() {
      this.hiddenSpaces = false;
      const selectedSpaceIds = this.selectedSpaces.map(item => item.spaceId);
      this.$root.$emit('spaces-changed', selectedSpaceIds);
    },
    menu() {
      this.endPressInPanel();
      if (this.menu && (this.hiddenSpaces || this.selectedSpaces.length)) {
        this.choice = 'space';
      }
      if (this.menu) {
        // Vuetify keeps the focus on the chip: it goes to the panel's checked option
        this.$nextTick(() => window.setTimeout(this.focusCheckedOption, 100));
      }
    }
  },
  async created() {
    const spaceId = eXo.env?.portal?.spaceId;
    const search = window.location.search?.substring(1);
    const parameters = new URLSearchParams(search);
    const spaceIds = parameters?.getAll('spaceId') || [];
    const filtered = spaceIds.length > 0;
    if (!filtered && spaceId && !this.ignoreCurrentSpace) {
      spaceIds.push(spaceId);
    }
    try {
      const spaces = (await Promise.all(spaceIds.map(id => this.getSpaceIfMember(id)))).filter(Boolean);
      // All at once: each change of the selection runs a search, and an empty one would drop the space filter
      if (spaces.length) {
        this.selectedSpaces.push(...spaces);
      } else {
        this.hiddenSpaces = filtered;
      }
    } finally {
      this.initialized = true;
    }
  },
  methods: {
    getSpaceIfMember(spaceId) {
      return this.$spaceService.getSpaceById(spaceId)
        .then(space => space?.isMember && { ...space, spaceId: space.id })
        .catch(() => null);
    },
    deleteSpace(space) {
      const index = this.selectedSpaces.findIndex( item => space.spaceId === item.spaceId);
      this.selectedSpaces.splice(index, 1);
    },
    removeHiddenSpaces() {
      this.selectedSpaces = [];
    },
    closeMenu() {
      this.menu = false;
    },
    closeToChip() {
      this.menu = false;
      this.$nextTick(() => this.$refs.menuActivator?.$el?.focus());
    },
    startPressInPanel() {
      this.pressInPanel = true;
      // the press ends wherever the button is released, inside the panel or out of it
      document.addEventListener('mouseup', this.endPressInPanel, {capture: true, once: true});
    },
    endPressInPanel() {
      this.pressInPanel = false;
      document.removeEventListener('mouseup', this.endPressInPanel, {capture: true});
    },
    closeWhenFocusLeaves(event) {
      // the space suggester's list is rendered outside the panel: moving into it keeps the panel open
      const target = event.relatedTarget;
      const panel = this.$refs.spaceFilterPanel?.$el;
      if (!target || !panel || panel.contains(target) || target.closest('.v-menu__content')) {
        return;
      }
      if (this.pressInPanel && target.contains(panel)) {
        // a mouse press on a part of the panel that takes no focus (a radio's label, its padding) focuses
        // the drawer around it: the focus goes back to the panel, where Escape and Tab close it
        this.$nextTick(() => this.focusCheckedOption());
      } else {
        this.menu = false;
      }
    },
    syncCheckedOption() {
      this.$refs.spaceFilterPanel?.$el?.querySelectorAll('input[type="radio"]')
        .forEach(input => input.checked = input.value === this.choice);
    },
    moveChoice(event) {
      if (event.target.type !== 'radio' || event.ctrlKey || event.altKey || event.metaKey
          || !['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(event.key)) {
        return;
      }
      // the browser's own arrow handling checks the next radio through a click that Vuetify cancels, so a screen
      // reader hears it unchecked before it is checked: with two options, every arrow key checks and focuses the
      // other one at once, before Vuetify updates the radios a tick later
      event.preventDefault();
      const next = [...event.currentTarget.querySelectorAll('input[type="radio"]')]
        .find(input => input !== event.target);
      next.checked = true;
      next.focus();
      this.choice = next.value;
    },
    focusCheckedOption() {
      const panel = this.$refs.spaceFilterPanel?.$el;
      (panel?.querySelector('input[type="radio"]:checked') || panel?.querySelector('input'))?.focus();
    },
  }
};
</script>
