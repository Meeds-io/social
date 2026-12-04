<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io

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
  <tr :key="space.id">
    <td align="center">
      <v-tooltip
        v-if="bulkOperationStatus === 'done'"
        top>
        <template #activator="{on, attrs}">
          <v-icon
            v-on="on"
            v-bind="attrs"
            class="fa-lg success--text my-auto pt-2">
            fa-check-circle
          </v-icon>
        </template>
        <span>{{ $t('social.spaces.administration.manageSpaces.successSpacesBulkOperation') }}</span>
      </v-tooltip>
      <v-tooltip
        v-else-if="bulkOperationStatus === 'error'"
        top>
        <template #activator="{on, attrs}">
          <v-icon
            v-on="on"
            v-bind="attrs"
            class="fa-lg error--text my-auto pt-2">
            fa-exclamation-circle
          </v-icon>
        </template>
        <span>{{ $t('social.spaces.administration.manageSpaces.errorSpacesBulkOperation') }}</span>
      </v-tooltip>
      <v-tooltip
        v-else-if="bulkOperationStatus === 'processing'"
        top>
        <template #activator="{on, attrs}">
          <v-icon
            v-on="on"
            v-bind="attrs"
            class="fa-lg primary--text my-auto pt-2">
            fa-spinner
          </v-icon>
        </template>
        <span>{{ $t('social.spaces.administration.manageSpaces.processingSpacesBulkOperation') }}</span>
      </v-tooltip>
      <v-checkbox
        v-else
        :input-value="selected"
        :disabled="$root.isBulkProcessing || bulkOperationStatus === 'disabled'"
        on-icon="fas fa-check-square fa-lg primary--text"
        off-icon="far fa-square fa-lg"
        class="my-auto pt-2"
        @change="changeCheckboxStatus" />
    </td>
    <td
      align="left"
      :width="headers[0].width">
      <!--
        One line, truncated with an ellipsis: on a narrow screen the name
        column is narrow (its minimum width, SpacesAdministrationList.vue, or
        the compact view's width), and the two-line clamp (text-truncate-2)
        splits in the middle a word wider than the column
      -->
      <space-avatar
        :space="space"
        text-truncate-class="text-truncate"
        link-target="_blank"
        link-style />
    </td>
    <template v-if="!$root.isCompactList">
      <td
        v-for="extension in $root.tableColumnExtensions"
        :key="extension.name"
        :width="extension.header.width"
        :align="extension.header.align || 'left'">
        <component
          :is="extension.componentName"
          :space="space" />
      </td>
    </template>
    <td
      v-if="!$root.isCompactList"
      :title="!spaceTemplateIcon && $t('social.spaces.administration.manageSpaces.noTemplate')"
      :width="!$root.isCompactList && headers[extensionsSize + 1].width"
      align="center">
      <v-tooltip
        v-if="spaceTemplateIcon"
        bottom>
        <template #activator="{attrs, on}">
          <v-icon
            v-on="on"
            v-bind="attrs"
            :aria-label="spaceTemplateName"
            size="20">
            {{ spaceTemplateIcon }}
          </v-icon>
        </template>
        {{ spaceTemplateName }}
      </v-tooltip>
      <span v-else>-</span>
    </td>
    <td
      v-if="!$root.isCompactList"
      :width="!$root.isCompactList && headers[extensionsSize + 2].width"
      align="center"
      class="position-relative text-no-wrap">
      <exo-user-avatars-list
        :users="sortedManagers"
        :default-length="space.managersCount"
        :margin-left="space.managersCount > 1 && 'ml-n5' || ''"
        :icon-size="33"
        :max="3"
        class="absolute-all-center"
        compact
        clickable
        popover
        @open-detail="$root.$emit('space-administration-managers-drawer-open', sortedManagers, space.displayName)" />
    </td>
    <td
      :width="headers[$root.isCompactList && 1 || (extensionsSize + 3)].width"
      align="center">
      <number-format
        :title="space.membersCount"
        :value="space.membersCount"
        use-k-suffix />
    </td>
    <td
      v-if="!$root.isCompactList"
      :width="!$root.isCompactList && headers[extensionsSize + 4].width"
      align="center">
      <v-btn
        :title="bindingStatusTitle"
        :disabled="$root.isBusy"
        icon
        @click="$root.$emit('space-administration-sync-members-drawer-open', space)">
        <v-icon :class="boundToGroup && 'success--text'" size="20">fa-users</v-icon>
      </v-btn>
    </td>
    <td
      :width="headers[$root.isCompactList && 2 || (extensionsSize + 5)].width"
      align="center">
      <spaces-administration-item-menu :space="space" />
    </td>
  </tr>
</template>
<script>
export default {
  props: {
    space: {
      type: Object,
      default: null,
    },
    headers: {
      type: Array,
      default: null,
    },
    selected: {
      type: Boolean,
      default: false,
    },
    select: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    menu: false,
    hoverMenu: false,
    bulkOperationStatus: null,
  }),
  computed: {
    spaceTemplate() {
      return this.$root.spaceTemplates?.find?.(t => t.id === Number(this.space.templateId));
    },
    spaceTemplateName() {
      return this.spaceTemplate?.name;
    },
    spaceTemplateIcon() {
      return this.spaceTemplate?.icon;
    },
    sortedManagers() {
      const managers = this.space.managers.slice();
      managers.sort((a, b) => this.$root.collator.compare(a.fullname.toLowerCase(), b.fullname.toLowerCase()));
      return managers;
    },
    boundToGroup() {
      return this.space.hasBindings;
    },
    totalBoundUsers() {
      return this.space.totalBoundUsers > 1000 ? `${parseInt(this.space.totalBoundUsers / 1000)}k` : this.space.totalBoundUsers || 0;
    },
    bindingStatusTitle() {
      return this.boundToGroup ? this.$t('social.spaces.administration.manageSpaces.bindingStatus.tooltip', {0: this.totalBoundUsers}) : this.$t('social.spaces.administration.manageSpaces.noBindingStatus.tooltip');
    },
    extensionsSize() {
      return this.$root.tableColumnExtensions.length;
    },
    selectedSpacesOperationStatus() {
      return this.$root.selectedSpacesOperationStatus;
    },
  },
  watch: {
    bulkOperationStatus() {
      if (this.bulkOperationStatus === 'processing') {
        const dimensions = this.$el.getBoundingClientRect();
        if ((dimensions.top + dimensions.height) > (window.innerHeight - 120)) {
          this.$el.scrollIntoView({
            behavior: 'smooth',
            block: 'start',
          });
        }
      }
    },
    hoverMenu() {
      if (!this.hoverMenu) {
        window.setTimeout(() => {
          if (!this.hoverMenu) {
            this.menu = false;
          }
        }, 200);
      }
    },
  },
  created() {
    this.$root.$on('spaces-administration-bulk-operation-status', this.changeProcessingStatus);
  },
  beforeDestroy() {
    this.$root.$off('spaces-administration-bulk-operation-status', this.changeProcessingStatus);
  },
  methods: {
    changeProcessingStatus(id, status) {
      if (!id || (id === this.space.id)) {
        this.bulkOperationStatus = status;
      }
    },
    changeCheckboxStatus(status) {
      // The checkbox is disabled while a bulk operation runs
      this.select(status);
    }
  },
};
</script>