<script setup lang="ts">
import { computed, shallowRef } from 'vue';

import MonacoEditor from 'monaco-editor-vue';
import type { Monaco, MonacoEditorInstance } from 'monaco-editor-vue';
import type * as MonacoEditorTypes from 'monaco-editor';

import { usePreferences } from '@vben/preferences';

const code = defineModel<string>({ required: true });

const emit = defineEmits<{
  validate: [markers: MonacoEditorTypes.editor.IMarker[]];
}>();

interface JavaScriptCheckResult {
  javascript: string;
  errors: string[];
}

const { isDark } = usePreferences();
const monacoApi = shallowRef<Monaco | null>(null);
const editorTheme = computed(() => isDark.value ? 'vs-dark' : 'vs');

const editorOptions: MonacoEditorTypes.editor.IStandaloneEditorConstructionOptions = {
  automaticLayout: true,
  bracketPairColorization: { enabled: true },
  cursorBlinking: 'smooth',
  fontFamily: 'Cascadia Code, Consolas, monospace',
  fontSize: 14,
  formatOnPaste: true,
  formatOnType: true,
  lineNumbers: 'on',
  minimap: { enabled: false },
  padding: { top: 16, bottom: 16 },
  quickSuggestions: { other: true, comments: false, strings: false },
  scrollBeyondLastLine: false,
  smoothScrolling: true,
  suggestOnTriggerCharacters: true,
  tabSize: 2,
  wordWrap: 'on',
};

function onMount(_instance: MonacoEditorInstance, monaco: Monaco) {
  monacoApi.value = monaco;
  const javascript = monaco.typescript;
  javascript.javascriptDefaults.setCompilerOptions({
    allowJs: true,
    allowNonTsExtensions: true,
    checkJs: false,
    module: javascript.ModuleKind.None,
    target: javascript.ScriptTarget.ES2020,
  });
  javascript.javascriptDefaults.setDiagnosticsOptions({
    ...javascript.javascriptDefaults.getDiagnosticsOptions(),
    noSemanticValidation: true,
    noSyntaxValidation: false,
  });
}

function onValidate(markers: MonacoEditorTypes.editor.IMarker[]) {
  emit('validate', markers);
}

async function validateCode(): Promise<JavaScriptCheckResult> {
  const monaco = monacoApi.value;
  const model = editorRef.value?.getModel();
  if (!monaco || !model) {
    throw new Error('代码编辑器尚未初始化');
  }

  const fileName = model.uri.toString();
  let getWorker: Awaited<ReturnType<typeof monaco.typescript.getJavaScriptWorker>>;
  try {
    getWorker = await monaco.typescript.getJavaScriptWorker();
  } catch (error) {
    // Monaco loads language workers lazily. In some Vite startup timings the editor
    // model exists before the JavaScript language mode has registered its worker.
    if (String(error) !== 'JavaScript not registered!') throw error;
    const languageMode = await import(
      'monaco-editor/languages/features/typescript/tsMode'
    );
    languageMode.setupJavaScript(monaco.typescript.javascriptDefaults);
    getWorker = await monaco.typescript.getJavaScriptWorker();
  }
  const worker = await getWorker(model.uri);
  const syntaxDiagnostics = await worker.getSyntacticDiagnostics(fileName);
  const errors = syntaxDiagnostics.map((diagnostic) => {
    const position = diagnostic.start === undefined ? null : model.getPositionAt(diagnostic.start);
    const prefix = position ? `第 ${position.lineNumber} 行：` : '';
    const detail = typeof diagnostic.messageText === 'string'
      ? diagnostic.messageText
      : diagnostic.messageText.messageText;
    return `${prefix}${detail}`;
  });

  if (errors.length > 0) {
    return { javascript: '', errors };
  }

  return { javascript: model.getValue(), errors: [] };
}

const editorRef = shallowRef<InstanceType<typeof MonacoEditor> | null>(null);

defineExpose({
  validateCode,
  focus: () => editorRef.value?.focus(),
});
</script>

<template>
  <div class="code-editor overflow-hidden rounded-lg border border-border">
    <MonacoEditor
      ref="editorRef"
      v-model="code"
      :height="480"
      language="javascript"
      :options="editorOptions"
      :theme="editorTheme"
      @mount="onMount"
      @validate="onValidate"
    />
  </div>
</template>

<style scoped>
.code-editor {
  min-height: 480px;
  background: hsl(var(--card));
}
</style>
