import typescriptEslint from '@typescript-eslint/eslint-plugin';
import tsParser from '@typescript-eslint/parser';
import templateParser from '@angular-eslint/template-parser';
import globals from 'globals';
import eslintPluginPrettierRecommended from 'eslint-plugin-prettier/recommended';
import eslintPluginImport from 'eslint-plugin-import';

const scripts = ['**/*.{js,mjs,cjs,ts}'];

export default [
  {
    files: ['**/*.js', '**/*.ts'],
    plugins: {
      '@typescript-eslint': typescriptEslint
    },
    languageOptions: {
      parser: tsParser,
      ecmaVersion: 2018,
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...globals.node
      },
      parserOptions: {
        project: './tsconfig.json',
        errorOnTypeScriptSyntacticAndSemanticIssues: true
      }
    }
  },
  { ...eslintPluginPrettierRecommended, files: scripts },
  { ...eslintPluginImport.flatConfigs.recommended, files: scripts },
  {
    files: scripts,
    rules: {
      'import/named': 'off',
      'import/no-unresolved': 'off'
    }
  },
  // Free text (Task names, comments, ...) is untrusted and always rendered as text, never as HTML. See "Free text" in
  // AGENTS.md. The rules below cover the ways to render a string as HTML.
  {
    files: scripts,
    rules: {
      'no-restricted-syntax': [
        'error',
        {
          selector: 'AssignmentExpression[left.property.name=/^(inner|outer)HTML$/]',
          message: 'Do not render strings as HTML. Use textContent, or remove() to remove an element.'
        },
        {
          selector: 'CallExpression[callee.property.name=/^(insertAdjacentHTML|bypassSecurityTrustHtml)$/]',
          message: 'Do not render strings as HTML.'
        }
      ]
    }
  },
  {
    files: ['**/*.ts'],
    ignores: ['**/*.spec.ts', '**/notification.service.ts'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          name: '@ngneat/hot-toast',
          importNames: ['HotToastService'],
          message: 'It renders strings as HTML. Use NotificationService instead.'
        }
      ]
    }
  },
  {
    files: ['**/*.html'],
    languageOptions: {
      parser: templateParser
    },
    rules: {
      'no-restricted-syntax': [
        'error',
        {
          selector: 'BoundAttribute[name=/^(innerHTML|outerHTML|srcdoc)$/i]',
          message: 'Do not render strings as HTML. Use {{ }} instead.'
        }
      ]
    }
  }
];
