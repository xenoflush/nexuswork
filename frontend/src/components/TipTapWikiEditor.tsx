import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { Node, mergeAttributes } from '@tiptap/core';
import { EditorContent, NodeViewWrapper, ReactNodeViewRenderer, useEditor } from '@tiptap/react';
import type { NodeViewProps } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import LinkExtension from '@tiptap/extension-link';
import Placeholder from '@tiptap/extension-placeholder';
import Table from '@tiptap/extension-table';
import TableRow from '@tiptap/extension-table-row';
import TableHeader from '@tiptap/extension-table-header';
import TableCell from '@tiptap/extension-table-cell';
import TaskList from '@tiptap/extension-task-list';
import TaskItem from '@tiptap/extension-task-item';
import {
  Bold,
  Code,
  ExternalLink,
  Heading1,
  Heading2,
  Italic,
  List,
  ListChecks,
  ListOrdered,
  PlusSquare,
  Sparkles,
  Strikethrough,
  Table as TableIcon,
} from 'lucide-react';
import type { IssueSummary } from '../types/nexus';

interface IssueEmbedContextValue {
  issueMap: Record<string, IssueSummary>;
  onOpenIssue: (issueKey: string) => void;
}

const IssueEmbedContext = createContext<IssueEmbedContextValue>({
  issueMap: {},
  onOpenIssue: () => {},
});

const WorkIssueEmbedNodeView: React.FC<NodeViewProps> = ({ node }) => {
  const { issueMap, onOpenIssue } = useContext(IssueEmbedContext);
  const attrs = node.attrs as { issueKey?: string; title?: string };
  const issueKey = (attrs.issueKey ?? '').toUpperCase();
  const liveIssue = issueMap[issueKey];

  return (
    <NodeViewWrapper className="my-2">
      <div
        contentEditable={false}
        onClick={() => issueKey && onOpenIssue(issueKey)}
        className="inline-flex items-center gap-3 px-3 py-2 rounded-lg border border-slate-200 bg-slate-50 hover:bg-blue-50/70 hover:border-blue-300 cursor-pointer transition shadow-sm max-w-full"
      >
        <span className="text-xs font-mono font-semibold text-blue-700 bg-blue-100 px-2 py-0.5 rounded">
          {issueKey || 'ISSUE'}
        </span>
        <span className="text-sm font-medium text-slate-800 truncate max-w-md">
          {liveIssue ? liveIssue.title : node.attrs.title || '연결된 이슈'}
        </span>
        {liveIssue && (
          <>
            <span
              className="text-xs px-2 py-0.5 rounded-full font-medium text-white shrink-0"
              style={{ backgroundColor: liveIssue.statusColor || '#475569' }}
            >
              {liveIssue.statusName}
            </span>
            {liveIssue.assigneeName && (
              <span className="text-xs text-slate-500 shrink-0">{liveIssue.assigneeName}</span>
            )}
          </>
        )}
        <ExternalLink className="w-3.5 h-3.5 text-slate-400 shrink-0" />
      </div>
    </NodeViewWrapper>
  );
};

const WorkIssueEmbedExtension = Node.create({
  name: 'workIssueEmbed',
  group: 'block',
  atom: true,
  addAttributes() {
    return {
      issueKey: { default: '' },
      title: { default: '' },
    };
  },
  parseHTML() {
    return [{ tag: 'div[data-work-issue-embed]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return ['div', mergeAttributes({ 'data-work-issue-embed': '' }, HTMLAttributes)];
  },
  addNodeView() {
    return ReactNodeViewRenderer(WorkIssueEmbedNodeView);
  },
});

const CalloutExtension = Node.create({
  name: 'callout',
  group: 'block',
  content: 'block+',
  addAttributes() {
    return {
      tone: { default: 'info' },
    };
  },
  parseHTML() {
    return [{ tag: 'div[data-callout]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      'div',
      mergeAttributes({ 'data-callout': '', class: 'p-3 my-2 rounded-lg bg-blue-50 border border-blue-200' }, HTMLAttributes),
      0,
    ];
  },
});

const PageLinkExtension = Node.create({
  name: 'pageLink',
  group: 'inline',
  inline: true,
  atom: true,
  addAttributes() {
    return {
      pageId: { default: null },
      title: { default: '' },
    };
  },
  parseHTML() {
    return [{ tag: 'span[data-page-link]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return ['span', mergeAttributes({ 'data-page-link': '', class: 'text-emerald-700 underline' }, HTMLAttributes)];
  },
});

const MentionExtension = Node.create({
  name: 'mention',
  group: 'inline',
  inline: true,
  atom: true,
  addAttributes() {
    return {
      userId: { default: null },
      label: { default: '' },
    };
  },
  parseHTML() {
    return [{ tag: 'span[data-mention]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return ['span', mergeAttributes({ 'data-mention': '', class: 'px-1.5 py-0.5 rounded bg-slate-100 text-blue-700' }, HTMLAttributes)];
  },
});

export const extractEmbeddedIssueKeys = (docJson: string): string[] => {
  try {
    const parsed = JSON.parse(docJson) as { type?: string; attrs?: { issueKey?: string }; content?: unknown[] };
    const keys = new Set<string>();
    const walk = (node: unknown) => {
      if (!node || typeof node !== 'object') {
        return;
      }
      const typed = node as { type?: string; attrs?: { issueKey?: string }; content?: unknown[] };
      if (typed.type === 'workIssueEmbed' && typed.attrs?.issueKey) {
        keys.add(typed.attrs.issueKey.toUpperCase());
      }
      if (Array.isArray(typed.content)) {
        typed.content.forEach(walk);
      }
    };
    walk(parsed);
    return Array.from(keys);
  } catch {
    return [];
  }
};

interface TipTapWikiEditorProps {
  pageId: number;
  contentJson: string;
  editable: boolean;
  liveIssues: IssueSummary[];
  availableIssues: IssueSummary[];
  onChangeJson: (nextJson: string) => void;
  onOpenIssue: (issueKey: string) => void;
  onRequestDeriveIssue: (selectedText: string) => void;
}

export const TipTapWikiEditor: React.FC<TipTapWikiEditorProps> = ({
  pageId,
  contentJson,
  editable,
  liveIssues,
  availableIssues,
  onChangeJson,
  onOpenIssue,
  onRequestDeriveIssue,
}) => {
  const [selectedText, setSelectedText] = useState('');
  const [showIssuePicker, setShowIssuePicker] = useState(false);

  const issueMap = useMemo(() => {
    const map: Record<string, IssueSummary> = {};
    liveIssues.forEach((item) => {
      map[item.issueKey.toUpperCase()] = item;
    });
    availableIssues.forEach((item) => {
      if (!map[item.issueKey.toUpperCase()]) {
        map[item.issueKey.toUpperCase()] = item;
      }
    });
    return map;
  }, [liveIssues, availableIssues]);

  const parsedInitial = useMemo(() => {
    try {
      return JSON.parse(contentJson);
    } catch {
      return { type: 'doc', content: [{ type: 'paragraph' }] };
    }
  }, [contentJson]);

  const editor = useEditor({
    extensions: [
      StarterKit,
      LinkExtension.configure({ openOnClick: !editable }),
      Placeholder.configure({ placeholder: '문서 내용을 입력하세요. 텍스트를 선택하면 바로 작업 이슈로 전환할 수 있습니다.' }),
      Table.configure({ resizable: false }),
      TableRow,
      TableHeader,
      TableCell,
      TaskList,
      TaskItem.configure({ nested: true }),
      WorkIssueEmbedExtension,
      CalloutExtension,
      PageLinkExtension,
      MentionExtension,
    ],
    content: parsedInitial,
    editable,
    onUpdate: ({ editor: current }) => {
      onChangeJson(JSON.stringify(current.getJSON()));
    },
    onSelectionUpdate: ({ editor: current }) => {
      const { from, to } = current.state.selection;
      if (to > from) {
        setSelectedText(current.state.doc.textBetween(from, to, ' ').trim());
      } else {
        setSelectedText('');
      }
    },
  });

  useEffect(() => {
    if (!editor) {
      return;
    }
    editor.setEditable(editable);
  }, [editor, editable]);

  useEffect(() => {
    if (!editor) {
      return;
    }
    const currentSerialized = JSON.stringify(editor.getJSON());
    if (contentJson && contentJson !== currentSerialized) {
      try {
        editor.commands.setContent(JSON.parse(contentJson), false);
      } catch {
        // Ignore malformed intermediate JSON
      }
    }
  }, [editor, pageId, contentJson]);

  const contextValue = useMemo(
    () => ({ issueMap, onOpenIssue }),
    [issueMap, onOpenIssue]
  );

  if (!editor) {
    return null;
  }

  return (
    <IssueEmbedContext.Provider value={contextValue}>
      <div className="rounded-xl border border-slate-200 bg-white shadow-sm">
        {editable && (
          <div className="flex flex-wrap items-center gap-1 px-3 py-2 border-b border-slate-200 bg-slate-50/80 rounded-t-xl relative">
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleHeading({ level: 1 }).run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('heading', { level: 1 }) ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="제목 1"
            >
              <Heading1 className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleHeading({ level: 2 }).run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('heading', { level: 2 }) ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="제목 2"
            >
              <Heading2 className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleBold().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('bold') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="굵게"
            >
              <Bold className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleItalic().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('italic') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="기울임"
            >
              <Italic className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleStrike().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('strike') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="취소선"
            >
              <Strikethrough className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleCodeBlock().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('codeBlock') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="코드 블록"
            >
              <Code className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleBulletList().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('bulletList') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="글머리 목록"
            >
              <List className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleOrderedList().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('orderedList') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="번호 목록"
            >
              <ListOrdered className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().toggleTaskList().run()}
              className={`p-1.5 rounded hover:bg-slate-200 ${editor.isActive('taskList') ? 'bg-slate-200 text-blue-700' : 'text-slate-600'}`}
              title="체크리스트"
            >
              <ListChecks className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => editor.chain().focus().insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run()}
              className="p-1.5 rounded hover:bg-slate-200 text-slate-600"
              title="표 삽입"
            >
              <TableIcon className="w-4 h-4" />
            </button>

            <div className="h-4 w-px bg-slate-300 mx-1" />

            <div className="relative">
              <button
                type="button"
                onClick={() => setShowIssuePicker((prev) => !prev)}
                className="flex items-center gap-1 px-2.5 py-1 rounded-md text-xs font-medium bg-blue-50 text-blue-700 hover:bg-blue-100 border border-blue-200"
              >
                <PlusSquare className="w-3.5 h-3.5" />
                작업 이슈 삽입
              </button>
              {showIssuePicker && (
                <div className="absolute left-0 top-9 z-30 w-72 max-h-60 overflow-y-auto rounded-lg bg-white shadow-lg border border-slate-200 divide-y divide-slate-100">
                  {availableIssues.length === 0 ? (
                    <div className="p-3 text-xs text-slate-500">삽입 가능한 이슈가 없습니다.</div>
                  ) : (
                    availableIssues.map((iss) => (
                      <button
                        key={iss.id}
                        type="button"
                        onClick={() => {
                          editor
                            .chain()
                            .focus()
                            .insertContent({
                              type: 'workIssueEmbed',
                              attrs: { issueKey: iss.issueKey, title: iss.title },
                            })
                            .run();
                          setShowIssuePicker(false);
                        }}
                        className="w-full text-left px-3 py-2 hover:bg-slate-50 flex items-center gap-2"
                      >
                        <span className="text-xs font-mono font-semibold text-blue-700">{iss.issueKey}</span>
                        <span className="text-xs text-slate-700 truncate">{iss.title}</span>
                      </button>
                    ))
                  )}
                </div>
              )}
            </div>

            {selectedText && (
              <button
                type="button"
                onClick={() => onRequestDeriveIssue(selectedText)}
                className="ml-auto flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium bg-indigo-600 text-white hover:bg-indigo-700 shadow-sm"
              >
                <Sparkles className="w-3.5 h-3.5" />
                선택 영역으로 이슈 생성
              </button>
            )}
          </div>
        )}

        <div className="p-6">
          <EditorContent editor={editor} />
        </div>
      </div>
    </IssueEmbedContext.Provider>
  );
};
