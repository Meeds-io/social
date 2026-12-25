<template>
  <div class="overflow-hidden">
    <div
      class="richEditor"
      :class="{
        'hide-toolbar': hideToolbar,
        'large-toolbar': largeToolbar,
      }">
      <textarea
        ref="editor"
        v-model="inputVal"
        :id="ckEditorInstanceId"
        cols="30"
        rows="10"
        class="textarea"></textarea>
      <v-progress-circular
        v-if="!editorReady"
        :width="3"
        indeterminate
        class="loadingRing position-absolute" />
      <div
        v-if="!hideCharsCount && !isMobile"
        :v-show="editorReady"
        :id="buttonId"
        :class="!validLength && 'tooManyChars' || ''"
        class="activityCharsCount line-height-normal d-flex align-center">
        {{ charsCount }}{{ maxLength > -1 && !hideCharsMaxCount ? ' / ' + maxLength : '' }}
        <i class="uiIconMessageLength ms-1 pb-2px"></i>
      </div>
    </div>
    <div v-if="containInvalidUsers" class="mt-4 text-subtitle">{{ $t('activity.composer.invalidUsers.message') }}</div>
    <attachments-image-input
      v-if="attachmentEnabled"
      v-show="displayAttachmentEditor"
      ref="attachmentsInput"
      :max-file-size="maxFileSize"
      :object-type="objectType"
      :object-id="objectId"
      :disable-paste="disableImageAttachmentPaste"
      :linkable="linkableImages"
      @changed="emitChanges" />
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: String,
      default: ''
    },
    placeholder: {
      type: String,
      default: ''
    },
    maxLength: {
      type: Number,
      default: -1
    },
    ckEditorId: {
      type: String,
      default: ''
    },
    ckEditorType: {
      type: String,
      default: 'activityContent'
    },
    suggestorTypeOfRelation: {
      type: String,
      default: 'mention_activity_stream'
    },
    enterMode: {
      type: Number,
      default: () => 3 // div
    },
    suggesterSpaceURL: {
      type: String,
      default: eXo.env.portal.spaceUrl
    },
    suggesterSpacePrettyName: {
      type: String,
      default: eXo.env.portal.spaceName
    },
    suggesterSpaceId: {
      type: String,
      default: eXo.env.portal.spaceId
    },
    activityId: {
      type: String,
      default: null,
    },
    templateParams: {
      type: Object,
      default: null,
    },
    autofocus: {
      type: Boolean,
      default: false
    },
    focusPosition: {
      type: String,
      default: () => 'end',
    },
    useExtraPlugins: {
      type: Boolean,
      default: false
    },
    useDraftManagement: {
      type: Boolean,
      default: false
    },
    contextName: {
      type: String,
      default: null
    },
    tagEnabled: {
      type: Boolean,
      default: true
    },
    contentLinkEnabled: {
      type: Boolean,
      default: false
    },
    oembed: {
      type: Boolean,
      default: false
    },
    oembedOnlyVideo: {
      type: Boolean,
      default: false
    },
    oembedMinWidth: {
      type: Number,
      default: () => 300,
    },
    oembedMaxWidth: {
      type: Number,
      default: () => 500,
    },
    maxFileSize: {
      type: Number,
      default: () => 20971520,
    },
    objectType: {
      type: String,
      default: null
    },
    objectId: {
      type: String,
      default: null
    },
    disabled: {
      type: Boolean,
      default: false
    },
    disableImageAttachment: {
      type: Boolean,
      default: false
    },
    disableImageAttachmentPaste: {
      type: Boolean,
      default: false
    },
    disableSuggester: {
      type: Boolean,
      default: false
    },
    hideCharsCount: {
      type: Boolean,
      default: false
    },
    hideCharsMaxCount: {
      type: Boolean,
      default: false
    },
    disableAutoGrow: {
      type: Boolean,
      default: false,
    },
    autoGrowMaxHeight: {
      type: Number,
      default: () => 300,
    },
    toolbarPosition: {
      type: String,
      default: () => 'bottom',
    },
    largeToolbar: {
      type: Boolean,
      default: false,
    },
    hideToolbar: {
      type: Boolean,
      default: false,
    },
    dense: {
      type: Boolean,
      default: false,
    },
    bodyClass: {
      type: String,
      default: null,
    },
    parentClass: {
      type: String,
      default: null,
    },
    linkableImages: {
      type: Boolean,
      default: false
    }
  },
  data: () => ({
    SMARTPHONE_LANDSCAPE_WIDTH: 768,
    inputVal: null,
    oembedParams: null,
    editor: null,
    baseUrl: eXo.env.server.portalBaseURL,
    containInvalidUsers: false,
    spaceId: null,
    step: 0,
    initializing: false,
    lookupCount: 0,
  }),
  computed: {
    ckEditorInstanceId() {
      return this.ckEditorId ? this.ckEditorId : this.ckEditorType;
    },
    buttonId() {
      return `btn_${this.ckEditorType}`;
    },
    editorReady() {
      return this.editor && this.editor.status === 'ready';
    },
    charsCount() {
      return this.inputVal && this.$utils.htmlToText(this.inputVal).length || 0;
    },
    validLength() {
      return this.charsCount <= this.maxLength;
    },
    isMobile() {
      return this.$vuetify.breakpoint.name === 'sm' || this.$vuetify.breakpoint.name === 'xs';
    },
    ckEditorConfigUrl() {
      return `${eXo.env.portal.context}/${eXo.env.portal.rest}/richeditor/configuration?type=${this.ckEditorType || 'default'}&v=${eXo.env.client.assetsVersion}`;
    },
    supportsOembed() {
      return this.oembed || this.templateParams;
    },
    attachmentEnabled() {
      return !this.disableImageAttachment && eXo.env.portal.editorAttachImageEnabled && this.objectType?.length && eXo.env.portal.attachmentObjectTypes?.indexOf(this.objectType) >= 0;
    },
    displayAttachmentEditor() {
      return this.attachmentEnabled && this.editorReady;
    },
  },
  watch: {
    inputVal() {
      this.updateInput(this.inputVal);
      if (this.editorReady) {
        if (this.supportsOembed) {
          this.setOembedParams({
            default_title: this.getContentToSave(this.inputVal),
            comment: this.getContentNoEmbed(this.inputVal),
          });
        } else {
          this.clearOembedParams();
        }
      }
    },
    oembedParams() {
      this.updateInput(this.inputVal);
    },
    editorReady() {
      if (this.editorReady) {
        this.$emit('ready');
        this.initOembedParams();
        this.updateInput(this.inputVal);
      } else {
        this.$emit('unloaded');
      }
    },
    validLength: {
      immediate: true,
      handler() {
        this.$emit('validity-updated', this.validLength);
      },
    },
    suggesterSpaceURL() {
      this.updateSpaceId();
    },
    suggesterSpaceId() {
      this.updateSpaceId();
    },
    suggesterSpacePrettyName() {
      this.updateSpaceId();
    },
    spaceId() {
      if (this.editor) {
        this.editor.config.spaceId = this.spaceId;
      }
    },
    displayAttachmentEditor(newVal, oldVal) {
      if (newVal && !oldVal) {
        this.$nextTick().then(() => this.$refs?.attachmentsInput?.init());
      }
    },
    editor() {
      if (this.editor) {
        this.lookupMentionedUsers();
      }
    },
    disabled() {
      if (this.editor) {
        this.editor.setReadOnly(this.disabled);
        this.editor.editable().$.setAttribute('contenteditable', `${!this.disabled}`);
      }
    },
    step() {
      if (this.step === 2) {
        this.init();
      }
    },
  },
  async created() {
    try {
      await this.$utils.includeExtensions('RichEditorExtension');
      // Load CKEditor only when needed
      await new Promise(resolve => window.require(['SHARED/commons-editor', 'SHARED/suggester', 'SHARED/tagSuggester'], resolve));
      document.addEventListener('activity-composer-edited', this.handleEditorInputChange);
      this.updateSpaceId();
    } finally {
      this.step++;
    }
  },
  mounted() {
    this.step++;
  },
  beforeDestroy() {
    document.removeEventListener('activity-composer-edited', this.handleEditorInputChange);
    this.destroyCKEditor();
  },
  methods: {
    init() {
      if (!this.value?.length && this.useDraftManagement) {
        const storageMessage =  localStorage.getItem(`activity-message-${this.contextName}`);
        const storageMessageObject =  storageMessage && JSON.parse(storageMessage) || {};
        const storageMessageText = storageMessageObject?.url === eXo.env.server.portalBaseURL && storageMessageObject?.text || '';
        this.initCKEditor(true, storageMessageText);
        this.updateInput(this.inputVal);
      } else {
        this.initCKEditor(true, DOMPurify.sanitize(this.value));
      }
    },
    initCKEditor(reset, textValue) {
      const self = this;
      window.require(['SHARED/commons-editor', 'SHARED/suggester', 'SHARED/tagSuggester'], function() {
        self.initCKEditorInstance(reset, textValue || DOMPurify.sanitize(self.value));
      });
    },
    async initCKEditorInstance(reset, textValue) {
      this.inputVal = textValue && this.getContentToEdit(textValue) || '';
      if (this.initializing || this.step < 2) {
        return;
      }
      this.initializing = true;
      const editor = CKEDITOR.instances[this.ckEditorInstanceId];
      if (editor && editor !== this.editor) {
        editor.status = 'not-ready';
      }
      this.editor = editor;
      if (this.editor && this.editor.destroy && !this.ckEditorType.includes('editActivity')) {
        if (reset) {
          editor.status = 'ready';
          this.editor.destroy(true);
        } else {
          this.initCKEditorData(textValue);
          this.setEditorReady();
          return;
        }
      }
      CKEDITOR.dtd.$removeEmpty['i'] = false;

      let extraPlugins = 'simpleLink,widget,editorplaceholder,formatOption,linkBalloon,vuetifyStyle';
      let removePlugins = 'image,maximize,resize';
      const toolbar = [
        ['Bold', 'Italic', 'BulletedList', 'NumberedList', 'Blockquote'],
      ];

      if (this.tagEnabled) {
        extraPlugins += ',tagSuggester';
        toolbar[0].push('tagSuggester');
      } else {
        removePlugins += ',tagSuggester';
      }

      const windowWidth = $(window).width();
      const windowHeight = $(window).height();
      if (windowWidth <= windowHeight || windowWidth >= this.SMARTPHONE_LANDSCAPE_WIDTH && !this.disableSuggester) {
        // Disable suggester on smart-phone landscape
        extraPlugins += ',suggester';
      }

      if (this.supportsOembed) {
        if (this.oembedOnlyVideo) {
          extraPlugins += ',embedsemanticOnlyVideo,embedbaseOnlyVideo';
          removePlugins += ',embedsemantic,embedbase';
        } else {
          extraPlugins += ',embedsemantic,embedbase';
          removePlugins += ',embedsemanticOnlyVideo,embedbaseOnlyVideo';
        }
      } else {
        removePlugins += ',embedsemantic,embedbase,embedsemanticOnlyVideo,embedbaseOnlyVideo';
      }

      if (!this.isMobile && !this.hideToolbar) {
        extraPlugins += ',emoji';
        toolbar[0].push('emoji');
      }
      if (this.attachmentEnabled) {
        extraPlugins += ',attachImage';
        toolbar[0].push('attachImage');
      }
      let ckEditorExtensions = [
        ...extensionRegistry.loadExtensions('RichEditor', 'ckeditor-extensions'),
        ...extensionRegistry.loadExtensions('RichEditor', `ckeditor-extensions-${this.ckEditorType || 'default'}`),
      ].filter(ext => this.useExtraPlugins || ext?.enabled?.(this.useExtraPlugins));
      let configOptions = {};
      if (ckEditorExtensions?.length) {
        ckEditorExtensions = await Promise.all(ckEditorExtensions.map(async ext => {
          if (ext.getExtension) {
            return await ext.getExtension({
              ckEditorType: this.ckEditorType,
              objectType: this.objectType,
              objectId: this.objectId,
            });
          } else {
            return ext;
          }
        }));
        ckEditorExtensions.forEach(ckEditorExtension => {
          if (ckEditorExtension?.extraPlugin) {
            extraPlugins += `,${ckEditorExtension.extraPlugin}`;
          }
          if (ckEditorExtension?.removePlugin) {
            removePlugins += `,${ckEditorExtension.removePlugin}`;
          }
          if (ckEditorExtension?.extraToolbarItem) {
            toolbar[0].push(ckEditorExtension.extraToolbarItem);
          }
          if (ckEditorExtension?.configOptions) {
            configOptions = {
              ...configOptions,
              ...ckEditorExtension.configOptions,
            };
          }
        });
      }
      if (this.contentLinkEnabled) {
        extraPlugins += ',insertContentLink';
        toolbar[0].push('InsertContentLink');
      }
      toolbar[0].unshift('formatOption');

      // this line is mandatory when a custom skin is defined
      CKEDITOR.basePath = '/commons-extension/ckeditor/';
      const self = this;
      const options = {
        customConfig: this.ckEditorConfigUrl,
        extraPlugins,
        removePlugins,
        editorplaceholder: this.placeholder,
        toolbar: this.hideToolbar ? [] : toolbar,
        toolbarLocation: this.toolbarPosition,
        toolbarCanCollapse: this.hideToolbar,
        ckEditorType: this.ckEditorType,
        objectType: this.objectType,
        objectId: this.objectId,
        allowedContent: true,
        enterMode: this.enterMode,
        typeOfRelation: this.suggestorTypeOfRelation,
        spaceURL: this.suggesterSpaceURL,
        spacePrettyName: this.suggesterSpacePrettyName,
        spaceId: this.spaceId || this.suggesterSpaceId,
        activityId: this.activityId,
        startupFocus: this.autofocus && this.focusPosition,
        pasteFilter: 'p; div; a[!href]; strong; i',
        supportsOembed: this.supportsOembed,
        bodyClass: this.dense ? `${this.bodyClass || ''} dense-margin` : this.bodyClass,
        readOnly: this.disabled,
        ...configOptions,
      };
      if (!this.disableAutoGrow) {
        options.autoGrow_onStartup = false;
        options.autoGrow_maxHeight = this.autoGrowMaxHeight;
      }
      let firstScrollableParent;
      $(this.$refs.editor).ckeditor({...options,
        on: {
          instanceReady: function (evt) {
            self.editor = evt.editor;
            this.initializing = false;
            self.watchContent(self.editor);
            // Setting a text or moving the editor in the page gives it a new content, without the listeners of the last one
            self.editor.on('contentDom', () => self.watchContent(self.editor));

            self.setEditorReady();
            if (self.autofocus) {
              window.setTimeout(() => self.setFocus(), 50);
            }
            firstScrollableParent = self.getScrollParent(document.querySelector('.richEditor'));
            firstScrollableParent.addEventListener('scroll', self.controlParentScroll);
            if (self.parentClass) {
              self.parentClass.split(' ')
                .map(a => a?.trim?.())
                .filter(a => a?.length)
                .forEach(a => {
                  try {
                    self.editor.container.addClass(a);
                  } catch (e) {
                    // eslint-disable-next-line no-console
                    console.warn('Error adding class ', a, ' in editor container', e);
                  }
                });
            }
          },
          embedHandleResponse: function (embedResponse) {
            self.installOembed(embedResponse);
          },
          requestCanceled: function () {
            this.clearOembedParams();
          },
          change: function (evt) {
            const newData = evt.editor.getData();
            self.inputVal = newData;
          },
          paste: function (evt) {
            const data = evt.data;
            if (data.dataValue) {
              data.dataValue = self.cleanPastedText(data.dataValue);
            }
            if (!self.disableImageAttachmentPaste && self.$refs?.attachmentsInput && evt.data.dataTransfer.getFilesCount() > 0) {
              const files = [];
              for (let i = 0; i < evt.data.dataTransfer.getFilesCount(); i++ ) {
                files.push(evt.data.dataTransfer.getFile(i));
              }
              self.$refs.attachmentsInput.uploadFiles(files);
            }
          },
          destroy: function () {
            if (self) {
              self.editor = null;
              firstScrollableParent?.removeEventListener?.('scroll', self.controlParentScroll);
            }
          }
        }
      });
    },
    cleanPastedText(text) {
      if (!text) {
        return text;
      }
      let cleaned = text;
      cleaned = cleaned.replaceAll(/[\u200B-\u200D\uFEFF]/g, '');
      cleaned = cleaned.replaceAll(/\u00A0/g, ' ');
      cleaned = cleaned.replaceAll(/\s+/g, ' ');
      return cleaned;
    },
    destroyCKEditor: function () {
      this.editor?.destroy?.(true);
      if (this.$refs.attachmentsInput) {
        this.$refs.attachmentsInput.reset();
      }
    },
    initCKEditorData: function(message) {
      this.inputVal = message && this.getContentToEdit(message) || '';
      try {
        if (this.editor) {
          this.editor.setData(this.inputVal);
          this.inputVal = this.editor.getData();
        }
      } catch (e) {
        // When CKEditor not initialized or is detroying
      }
    },
    reset() {
      this.initCKEditorData('');
      if (this.$refs.attachmentsInput) {
        this.$refs.attachmentsInput.reset();
      }
    },
    unload() {
      if (this.editor) {
        this.$set(this.editor, 'status', 'not-ready');
      }
    },
    setEditorReady() {
      if (this.editor) {
        this.$set(this.editor, 'status', 'ready');
      }
    },
    setFocus(force, end) {
      if (this.editorReady && (force || this.autofocus)) {
        window.setTimeout(() => {
          this.$nextTick().then(() => {
            this.editor?.focus?.();
            if (end && this.editor?.editable?.()) {
              const range = this.editor.createRange();
              range.moveToElementEditEnd(this.editor.editable());
              this.editor.getSelection().selectRanges([range]);
            }
          });
        }, 200);
      }
    },
    getMessage() {
      return this.editor?.getData() || '';
    },
    installOembed: function(embedResponse) {
      const response = embedResponse?.data?.data?.response;
      if (this.supportsOembed && response) {
        const oembedUrl = response.url;
        const oembedParams = {
          link: oembedUrl || '-',
          image: response.type !== 'video' && response.thumbnail_url || '-',
          html: response.type === 'video' && response.html || '-',
          title: response.title || '-',
          description: response.description || '-',
          previewHeight: response.thumbnail_height || '-',
          previewWidth: response.thumbnail_width || '-',
          default_title: this.getContent(this.inputVal, false),
          comment: this.getContentNoEmbed(this.inputVal),
        };
        if (oembedParams.image !== '-') {
          this.getAverageColor(oembedParams.image)
            .then(data => {
              oembedParams.bgColor = data?.bgColor || 'rgb(231, 231, 231)';
              oembedParams.previewHeight = data?.height || '-';
              oembedParams.previewWidth = data?.width || '-';
            })
            .finally(() => {
              this.setOembedParams(oembedParams);
            });
        } else {
          this.setOembedParams(oembedParams);
        }  
      } else {
        this.clearOembedParams();
      }
    },
    saveAttachments() {
      if (this.$refs.attachmentsInput) {
        return this.$refs.attachmentsInput.save();
      }
    },
    getContentToEdit(content) {
      if (!content) {
        return '';
      }
      content = content.replace(/@([A-Za-z0-9_'.+-]+:[0-9]+)/g, '');
      const mentionedUsers =  content.match(/@([A-Za-z0-9_'.+-]+(:[0-9]+)?)/g)?.map(a => a.replace('@', '')) || null;
      if (mentionedUsers?.length) {
        this.replaceSuggestedUsers(mentionedUsers, this.spaceId);
      }
      if (content.includes('<oembed>') && content.includes('</oembed>')) {
        const oembedUrl = window.decodeURIComponent(content.match(/<oembed>\n* *(.*)\n*<\/oembed>/i)[1]);
        content = content.replace(/\n* *<oembed>(.*)\n*<\/oembed>/g, '');
        if (this.supportsOembed) {
          content = `${content}<oembed>${oembedUrl}</oembed>`;
        }
      }
      content = content.replace(/]]&gt;/g, ']]>');
      content = content.replace(/&lt;!\[CDATA\[/g, '<![CDATA[');
      content = content.replace(/<div><!\[CDATA\[(.*)]]><\/div>/g, '');
      return this.replaceWithSuggesterClass(content);
    },
    getContentToCompare(content) {
      return this.getContentNoEmbed(content);
    },
    getContentToSave(content) {
      content = this.replaceSuggesterHtmlToText(content);
      return this.getContent(content, true);
    },
    getContent(content, cleanOembedParams) {
      if (!content) {
        content = '';
      } else {
        content = this.$utils.replaceHtmlEntites(content);
      }
      if (!content.includes('<oembed>') && cleanOembedParams && this.oembedParams) {
        this.clearOembedParams();
      } else if (!this.templateParams && (this.oembedParams?.url || this.oembedParams?.link)) {
        content = content.replace(/<oembed>\n* *(.*)\n*<\/oembed>/g, '');
        const link = this.oembedParams?.url || this.oembedParams?.link;
        content = `${content}<oembed>${window.encodeURIComponent(link?.trim?.())}</oembed>`;
      } else if (content.includes('<oembed>') && content.includes('</oembed>')) {
        const oembedUrl = content.match(/<oembed>\n* *(.*)\n*<\/oembed>/i)[1];
        content = content.replace(/<oembed>\n* *(.*)\n*<\/oembed>/g, `<oembed>${oembedUrl?.trim?.()}</oembed>`);
      }
      return this.getContentWithOembedHtml(content);
    },
    getContentWithOembedHtml(content) {
      content = content.replace(/<div><!\[CDATA\[(.*)]]><\/div>/g, '');
      let html = null;
      let aspectRatio = 16 / 9;
      if (!this.templateParams) {
        if (this.oembedParams?.html && this.oembedParams?.html !== '-') {
          html = this.oembedParams.html;
        }
        if (this.editor?.document?.getBody) {
          const body = this.editor.document.getBody().$;
          if (body && body.querySelector('[data-widget="embedSemantic"] div')) {
            const element = body.querySelector('[data-widget="embedSemantic"] div');
            if (element) {
              if (!html) {
                html = element.innerHTML;
              }
              aspectRatio = element.offsetWidth / element.offsetHeight;
            }
          }
        }
      }
      if (html) {
        const style = `
          position: relative;
          display: flex;
          margin: auto;
          min-height: ${parseInt(this.oembedMinWidth / aspectRatio)}px;
          min-width: ${this.oembedMinWidth}px;
          width: 100%;
          max-width: ${this.oembedMaxWidth}px;
          aspect-ratio: ${aspectRatio};
        `;
        html = html.replace(/<div>(.*)<\/div>/g, '$1');
        html = `<div style="${style}">${html}</div>`;
        content = `${content}<div><![CDATA[${window.encodeURIComponent(html)}]]></div>`;
      }
      return content;
    },
    getContentNoEmbed(content) {
      if (!content) {
        return '';
      }
      if (content.includes('<oembed>') && content.includes('</oembed>')) {
        const oembedUrl = window.decodeURIComponent(content.match(/<oembed>\n* *(.*)\n*<\/oembed>/i)[1]);
        content = content.replace(/<oembed>\n* *(.*)\n*<\/oembed>/g, `<oembed>${oembedUrl}</oembed>`);
      }
      if (content.includes('<a') && content.includes('</a>')) {
        const tempdiv = this.parseInert(content);
        const links = tempdiv.getElementsByTagName('a');
        for (const link of links) {
          const rawHref = link.getAttribute('href');
          let href = '';
          if (rawHref !== null) {
            try {
              href = new URL(rawHref, window.location.href).href;
            } catch (e) {
              href = rawHref;
            }
          }
          if (href.indexOf(window.location.origin) === -1) {
            link.setAttribute('target', '_blank');
            link.setAttribute('rel', 'nofollow noopener noreferrer');
          }
          if (link.text.length > 75) {
            link.setAttribute('title', href);
            link.setAttribute('Aria-label', href);
            link.text = `${link.text.substring(0,75)  }...`;
          }
        }
        content = tempdiv.innerHTML;
      }
      content = content.replace(/<div><!\[CDATA\[(.*)]]><\/div>/g, '');
      return content;
    },
    updateInput(content) {
      if (this.editorReady) {
        const message = this.getContentToSave(content);
        if (!this.activityId && this.useDraftManagement && this.contextName) {
          localStorage.setItem(`activity-message-${this.contextName}`,  JSON.stringify({'url': this.baseUrl, 'text': this.inputVal}));
        }
        this.$emit('input', message);
      }
    },
    initOembedParams() {
      this.setOembedParams({});
    },
    clearOembedParams() {
      this.setOembedParams(null);
    },
    setOembedParams(params) {
      if (this.supportsOembed) {
        if (!this.oembedParams) {
          this.oembedParams = this.templateParams || {};
        }
        if (params) {
          Object.assign(this.oembedParams, params);
        } else {
          Object.assign(this.oembedParams, {
            link: '-',
            image: '-',
            html: '-',
            title: '-',
            description: '-',
            previewHeight: '-',
            previewWidth: '-',
            default_title: '-',
            comment: '-',
          });
        }
      } else {
        this.oembedParams = null;
      }
    },
    /**
     * Parses editor content in a document of its own, where nothing it holds is loaded or run.
     * @param {string} html - the editor content
     * @returns {HTMLElement} the body of that document
     */
    parseInert(html) {
      return new DOMParser().parseFromString(`<!DOCTYPE html><body>${html || ''}`, 'text/html').body;
    },
    /**
     * Builds a mention element with DOM calls on the document of the given node, the displayed name being a text node.
     * @param {HTMLElement} owner - a node of the inert document
     * @param {string} name - the displayed name
     * @param {string} value - the mentioned value
     * @param {string} iconClass - the class of the icon shown before the name, none for a user mention
     * @returns {HTMLElement} the mention element, not inserted yet
     */
    createInertMention(owner, name, value, iconClass) {
      const doc = owner.ownerDocument;
      const create = (tag, attributes) => {
        const element = doc.createElement(tag);
        Object.keys(attributes).forEach(key => element.setAttribute(key, attributes[key]));
        return element;
      };
      const mention = create('span', {
        'class': 'atwho-inserted',
        'data-atwho-at-query': '@',
        'data-atwho-at-value': value,
        'contenteditable': 'false',
      });
      const inner = create('span', iconClass ? {'class': 'exo-mention'} : {'class': 'exo-mention', 'contenteditable': 'false'});
      if (iconClass) {
        inner.append(create('i', {
          'aria-hidden': 'true',
          'class': `v-icon fa ${iconClass}`,
          'style': 'font-size: 16px;',
        }));
      }
      const closeLink = create('a', {'data-cke-survive': '', 'href': '#', 'class': 'remove'});
      closeLink.append(create('i', {'data-cke-survive': '', 'class': 'uiIconClose uiIconLightGray'}));
      inner.append(doc.createTextNode(name), closeLink);
      mention.append(inner);
      return mention;
    },
    replaceWithSuggesterClass(message) {
      message = message.replace(/&nbsp;|&#160;/g, ' ');
      message = message.replace(/\u00A0/g, ' ');
      const tempdiv = $(this.parseInert(message));
      const createInertMention = this.createInertMention;
      tempdiv.find('a[href*="/profile"]')
        .each(function() {
          const href = this.getAttribute('href');
          this.replaceWith(createInertMention(this, this.textContent, href.substring(href.lastIndexOf('/')+1)));
        });
      tempdiv.find('a.group-role-mention')
        .each(function() {
          const role = $(this).data('role');
          const identityId = $(this).data('identity-id');
          let icon;
          if (role === 'member') {
            icon = 'fa-users';
          } else if (role === 'manager') {
            icon = 'fa-user-cog';
          } else if (role === 'redactor') {
            icon = 'fa-user-edit';
          } else if (role === 'publisher') {
            icon = 'fa-paper-plane';
          }

          this.replaceWith(createInertMention(this, this.textContent, `${role}:${identityId}`, icon || 'undefined'));
        });
      return tempdiv[0].innerHTML;
    },
    /**
     * Reports every text entered in the current content of the editor, with or without a key press, and removes a
     * mention when its cross is clicked.
     * @param {object} editor - the CKEditor instance
     * @returns {void}
     */
    watchContent(editor) {
      const editable = editor?.editable?.();
      if (!editable) {
        return;
      }
      this.composing = false;
      editable.on('input', () => editor.fire('change'));
      editable.on('compositionstart', () => this.composing = true);
      editable.on('compositionend', () => this.composing = false);
      $(editable.$).on('click', '.atwho-inserted .remove', event => {
        $(event.target).closest('[data-atwho-at-query]').remove();
        editor.fire('change');
      });
    },
    replaceValidSuggestedUser(message, profile, pattern) {
      return message.replace(new RegExp(pattern, 'g'), ExtendedDomPurify.purify(`
                      <span class="atwho-inserted" data-atwho-at-query="@${profile.username}" data-atwho-at-value="${profile.username}" contenteditable="false">
                        <span class="exo-mention">${profile.fullname}${profile.isExternal === 'true' ? ` (${  this.$t('UsersManagement.type.external')  })` : ''}${profile.accountKind ? ` (${  this.$t(`accountKind.label.${profile.accountKind}`)  })` : ''}<a href="#" class="remove"><i class="uiIconClose uiIconLightGray"></i></a></span>
                      </span>
                    `));
    },
    replaceInvalidSuggestedUser(message, profile, pattern) {
      return message.replace(new RegExp(pattern, 'g'), ExtendedDomPurify.purify(`
                      <span class="atwho-inserted" data-atwho-at-query="@${profile.username}" data-atwho-at-value="" contenteditable="false" title="${this.$t('activity.composer.invalidUser.message')}">
                        <span class="exo-mention">
                          <i aria-hidden="true" class="v-icon notranslate fa fa-exclamation-triangle theme--light orange--text error-color" style="font-size: 16px;">
                          </i>
                          <del>${profile.fullname}${profile.isExternal === 'true' ? ` (${  this.$t('UsersManagement.type.external')  })` : ''}${profile.accountKind ? ` (${  this.$t(`accountKind.label.${profile.accountKind}`)  })` : ''}</del>
                          <a href="#" class="remove">
                            <i class="uiIconClose uiIconLightGray"></i>
                          </a>
                        </span>
                      </span>
                    `));
    },
    /**
     * Looks up the users mentioned in the text of the editor, for the current space.
     * @returns {void}
     */
    lookupMentionedUsers() {
      // Ignores the answer of an earlier lookup, even when the text mentions nobody any more
      this.lookupCount++;
      const mentionedUsers = this.inputVal?.replace(/@([A-Za-z0-9_'.+-]+:[0-9]+)/g, '')
        .match(/@([A-Za-z0-9_'.+-]+)/g)?.map(name => name.replace('@', ''));
      if (mentionedUsers?.length) {
        this.replaceSuggestedUsers(mentionedUsers, this.spaceId);
      }
    },
    /**
     * Looks up the mentioned users, then shows each one found by its full name in the text the editor then holds, and
     * the others as the @username written.
     * @param {Array<string>} mentionedUsers - the user names written after an @
     * @param {string|number} spaceId - the space they have to be a member of, if any
     * @returns {void}
     */
    replaceSuggestedUsers(mentionedUsers, spaceId) {
      this.containInvalidUsers = false;
      const lookup = ++this.lookupCount;
      Promise
        .all(mentionedUsers.map(username => {
          return this.$identityService.getIdentityByProviderIdAndRemoteId('organization', username)
            .then(identity => {
              if (!identity?.profile) {
                return null;
              }
              if (spaceId) {
                return this.$spaceService.isSpaceMember(spaceId, username)
                  .then(isMember => {
                    if (isMember) {
                      const profile = identity.profile;
                      profile.isMember = isMember;
                      return profile;
                    } else {
                      return null;
                    }
                  });
              } else {
                const profile = identity.profile;
                profile.isMember = true;
                return profile;
              }
            })
            .catch(() => null);
        }))
        .then(userProfiles => userProfiles.filter(p => p))
        .then(userProfiles => {
          if (lookup !== this.lookupCount) {
            // A later lookup, for another space or another text, replaces this one
            return;
          }
          this.containInvalidUsers = !!userProfiles.find(profile => profile.isMember !== true);
          this.hideMentionedUsers(mentionedUsers.filter(username => !userProfiles.some(profile => profile.username === username)));
          this.showMentionedUsers(userProfiles, lookup);
        });
    },
    /**
     * Writes back as @username the mentions of users who are not found, or not members of the space chosen since.
     * @param {Array<string>} usernames - the user names
     * @returns {void}
     */
    hideMentionedUsers(usernames) {
      const editor = this.editor;
      const mentions = Array.from(editor?.editable?.()?.$.querySelectorAll('[data-atwho-at-value]') || [])
        .filter(mention => usernames.includes(mention.dataset.atwhoAtValue));
      if (mentions.length) {
        editor.fire('saveSnapshot');
        mentions.forEach(mention => {
          // The server reads a name up to the next space, punctuation included
          const suffix = /^\S/.test(mention.nextSibling?.textContent || '') ? ' ' : '';
          mention.replaceWith(`@${mention.dataset.atwhoAtValue}${suffix}`);
        });
        editor.fire('updateSnapshot');
        editor.fire('change');
      }
    },
    /**
     * Shows by their full name the users written as @username in the editor. Only these names are replaced, never the
     * whole text: the user may have typed since the lookup started, and keeps the cursor and the typed text. A name the
     * user is typing at waits for the next change.
     * @param {Array<object>} userProfiles - the profiles found
     * @param {number} lookup - the lookup that found them, ignored once a later one has started
     * @returns {void}
     */
    showMentionedUsers(userProfiles, lookup) {
      const editor = this.editor;
      const editable = editor?.editable?.();
      if (!editable || !userProfiles.length || lookup !== this.lookupCount) {
        return;
      }
      const profiles = new Map(userProfiles.map(profile => [profile.username, profile]));
      const names = this.findMentionedNames(editable.$, profiles);
      // Changing the text under an input method loses what it is composing
      const replaceable = this.composing ? [] : names.filter(name => !this.isTypingAt(name));
      if (replaceable.length) {
        editor.fire('saveSnapshot');
        // From the last one to the first one, so that the positions found in a same text node remain valid
        replaceable.reverse().forEach(name => this.replaceMentionedName(editor, name));
        editor.fire('updateSnapshot');
        editor.fire('change');
      }
      if (replaceable.length < names.length) {
        editor.once('change', () => window.setTimeout(() => this.showMentionedUsers(userProfiles, lookup)));
      }
    },
    /**
     * @param {HTMLElement} body - the editable element
     * @param {Map} profiles - the profiles to find, by user name
     * @returns {Array<object>} each @username written as text, in the order of the text
     */
    findMentionedNames(body, profiles) {
      const names = [];
      const walker = body.ownerDocument.createTreeWalker(body, NodeFilter.SHOW_TEXT);
      while (walker.nextNode()) {
        const node = walker.currentNode;
        if (!node.parentElement.closest('[data-atwho-at-query], a')) {
          for (const match of node.data.matchAll(/@([A-Za-z0-9_'.+-]+)/g)) {
            // What is typed right after a name can be read as a part of it: @john. or @john's
            const username = [match[1], match[1].replace(/('s|[.'+-]+)$/, '')].find(name => profiles.has(name));
            if (username) {
              names.push({node, start: match.index, text: `@${username}`, profile: profiles.get(username)});
            }
          }
        }
      }
      return names;
    },
    /**
     * @param {Node} container - the node holding one end of the selection
     * @param {number} offset - the position in this node
     * @returns {Array} the same position, in the text node it touches if there is one
     */
    toTextPosition(container, offset) {
      const previous = container?.childNodes[offset - 1];
      const next = container?.childNodes[offset];
      if (previous?.nodeType === Node.TEXT_NODE) {
        return [previous, previous.length];
      } else if (next?.nodeType === Node.TEXT_NODE) {
        return [next, 0];
      }
      return [container, offset];
    },
    /**
     * Whether the user is typing this name: the list of people offers someone for it, or the cursor is inside the name.
     * @param {object} name - the name, as found by findMentionedNames
     * @returns {boolean} true when the name has to stay as written for now
     */
    isTypingAt({node, start, text}) {
      if (node.parentElement.closest('.atwho-query') && $('.atwho-view:visible li').is((_index, item) => !!$(item).data('item-data'))) {
        return true;
      }
      const selection = node.ownerDocument.getSelection() || {};
      const [container, offset] = this.toTextPosition(selection.focusNode, selection.focusOffset);
      return container === node && offset > start && offset < start + text.length;
    },
    /**
     * Replaces one @username by its mention element. The cursor stays in the text around it.
     * @param {object} editor - the CKEditor instance
     * @param {object} name - the name, as found by findMentionedNames
     * @returns {void}
     */
    replaceMentionedName(editor, {node, start, text, profile}) {
      // The whole name is the pattern to replace: written in a pattern, a character such as + would not match itself
      const html = profile.isMember ? this.replaceValidSuggestedUser(text, profile, '.+') : this.replaceInvalidSuggestedUser(text, profile, '.+');
      const holder = node.ownerDocument.createElement('div');
      holder.innerHTML = editor.dataProcessor.toHtml(html, {context: 'p', fixForBody: false});
      const mention = holder.querySelector('[data-atwho-at-query]');
      // Set again as the sanitizer removes it, or the browser types inside the mention
      mention.setAttribute('contenteditable', 'false');
      // The blanks of the template would hide the space written after the name, which the browser then drops
      Array.from(mention.childNodes)
        .filter(child => child.nodeType === Node.TEXT_NODE)
        .forEach(child => child.remove());

      const selection = node.ownerDocument.getSelection() || {};
      const positions = [
        this.toTextPosition(selection.anchorNode, selection.anchorOffset),
        this.toTextPosition(selection.focusNode, selection.focusOffset),
      ];
      // What follows an @ is wrapped by the people suggester as its search, which a mention must not be part of
      const search = node.parentElement.closest('.atwho-query');
      search?.replaceWith(...search.childNodes);
      const nameNode = node.splitText(start);
      const nextNode = nameNode.splitText(text.length);
      nameNode.replaceWith(mention);
      if (positions.some(([container]) => container === node)) {
        const end = start + text.length;
        selection.setBaseAndExtent(...positions.flatMap(([container, offset]) => {
          if (container !== node) {
            return [container, offset];
          }
          return offset < end ? [node, Math.min(offset, start)] : [nextNode, offset - end];
        }));
      }
    },
    replaceSuggesterHtmlToText(message) {
      const tempdiv = $(this.parseInert(message));
      tempdiv.find('[data-atwho-at-value]')
        .each(function() {
          const value = $(this).attr('data-atwho-at-value');
          const pattern = new RegExp(`<span class="atwho-inserted"[^>]* data-atwho-at-value="${value}"[^>]*>(.*?)</span> ?</span>(?=(&nbsp;|\\s|</)?)`, 'g');
          // The server reads a name up to the next space, punctuation included
          message = message.replace(pattern, (_mention, _name, separator) => {
            const suffix = typeof separator === 'string' ? '' : ' ';
            return value ? `@${value}${suffix}` : '';
          });
        });
      return message;
    },
    updateSpaceId() {
      if (this.suggesterSpaceId) {
        if (!this.spaceId) {
          this.spaceId = this.suggesterSpaceId;
        }
        if (this.editorReady) {
          this.lookupMentionedUsers();
        }
      } else if (this.suggesterSpaceURL || this.suggesterSpacePrettyName) {
        this.getSpaceId()
          .then(() => {
            if (this.editorReady) {
              this.lookupMentionedUsers();
            }
          });
      } else {
        this.spaceId = null;
        if (this.editorReady) {
          this.lookupMentionedUsers();
        }
      }
    },
    getSpaceId() {
      if (this.suggesterSpacePrettyName) {
        return this.$spaceService.getSpaceByPrettyName(this.suggesterSpacePrettyName)
          .then(space => this.spaceId = space.id);
      } else if (this.suggesterSpaceURL) {
        return this.$spaceService.getSpaceByGroupSuffix(this.suggesterSpaceURL)
          .then(space => this.spaceId = space.id);
      }
    },
    getScrollParent(element, includeHidden) {
      let style = getComputedStyle(element);
      const excludeStaticParent = style.position === 'absolute';
      const overflowRegex = includeHidden ? /(auto|scroll|hidden)/ : /(auto|scroll)/;
      if (style.position === 'fixed') {
        return document.body;
      }
      for (let parent = element; (parent = parent.parentElement);) {
        style = getComputedStyle(parent);
        if (excludeStaticParent && style.position === 'static') {
          continue;
        }
        if (overflowRegex.test(style.overflow + style.overflowY + style.overflowX)) {
          return parent;
        }
      }
      return document.body;
    },
    controlParentScroll() {
      document.dispatchEvent(new CustomEvent ('parent-element-scrolled'));
    },
    emitChanges(attachements, changed){
      this.$emit('attachments-edited', attachements, changed);
    },
    getAverageColor(imgElem) {
      let imgDetail = {
        bgColor: 'rgb(231, 231, 231)',
        width: '-',
        height: '-'
      };
      return this.loadImage(imgElem)
        .then(data => {
          const imgData = data?.imgData || '';
          const blockSize = 5,
            rgb = { r: 0, g: 0, b: 0};
          if (Object.keys(imgData).length) {
            let i = -4, count = 0;
            const length = imgData.data.length;
            while ( (i += blockSize * 4) < length) {
              ++count;
              rgb.r += imgData.data[i];
              rgb.g += imgData.data[i+1];
              rgb.b += imgData.data[i+2];
            }
            // ~~ used to floor values
            rgb.r = ~~(rgb.r/count);
            rgb.g = ~~(rgb.g/count);
            rgb.b = ~~(rgb.b/count);
          }
          imgDetail = {
            bgColor: `rgb(${rgb.r},${rgb.g},${rgb.b})`,
            height: data?.height || '-',
            width: data?.width || '-'
          };
          return imgDetail;
        })
        .catch(e => {
          console.debug('Error while computing image background color', e); // eslint-disable-line no-console
          return imgDetail;
        });
    },
    loadImage(img) {
      return new Promise((resolve, reject) => {
        const height = 100;
        const width = 150;
        try {
          const canvas = document.createElement('canvas');
          canvas.height = height;
          canvas.width = width;
          const context = canvas.getContext && canvas.getContext('2d');
          context.imageSmoothingEnabled = true;
          const imageElement = new Image();
          imageElement.src = img;
          imageElement.crossOrigin = 1;
          imageElement.onload = () => {
            context.drawImage(imageElement, 0, 0, width, height);
            resolve({
              'imgData': context.getImageData(0, 0, width, height),
              'width': imageElement.naturalWidth,
              'height': imageElement.naturalHeight
            });
          };
          imageElement.onerror = e => reject(e);
        } catch (e) {
          reject(e);
        }
      });
    },
    handleEditorInputChange() {
      let content = this.editor.getData();
      content = this.replaceWithSuggesterClass(content);
      this.inputVal = content;
      this.updateInput(this.inputVal);
      if (this.editorReady && this.supportsOembed) {
        this.setOembedParams({
          default_title: this.getContentToSave(this.inputVal),
          comment: this.getContentNoEmbed(this.inputVal),
        });
      }
    }
  }
};
</script>
