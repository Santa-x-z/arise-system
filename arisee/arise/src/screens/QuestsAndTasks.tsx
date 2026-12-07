import React, { useState } from 'react';
import { CheckCircle2, Circle, Edit3, Plus, Trash2 } from 'lucide-react';
import { useArise } from '../context/AriseContext';
import { getTodayDateKey } from '../engine/rpgEngine';
import type { QuestTask } from '../types/arise';

export const QuestsScreen: React.FC = () => {
  const { quests, toggleQuestCompletion, createQuestOrTask, deleteQuestOrTask, setScreen } = useArise();
  const today = getTodayDateKey();
  const [title, setTitle] = useState('');
  const [xpReward, setXpReward] = useState(100);

  const dailyQuests = quests.filter((q) => q.kind === 'daily_quest');
  const completedCount = dailyQuests.filter((q) => q.status === 'completed').length;

  const handleAddCustomQuest = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    await createQuestOrTask({
      title: title.trim(),
      description: 'Custom player quest objective',
      kind: 'daily_quest',
      category: 'Personal',
      priority: 'medium',
      dueDate: today,
      recurring: 'none',
      xpReward,
    });
    setTitle('');
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Daily Quests</h1>
          <p className="text-xs text-[#8B9BB4] font-mono-tabular">
            {completedCount} / {dailyQuests.length} Cleared
          </p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('tasks')}
          className="min-h-[44px] px-4 rounded-xl arise-glass text-xs font-medium text-[#91E8FF]"
        >
          Task Manager
        </button>
      </div>

      <section className="arise-glass-elevated rounded-2xl p-5 space-y-3">
        {dailyQuests.map((q) => {
          const done = q.status === 'completed';
          return (
            <div
              key={q.id}
              className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3.5 flex items-center justify-between gap-3"
            >
              <button
                type="button"
                onClick={() => void toggleQuestCompletion(q.id)}
                className="flex items-start gap-3 text-left flex-1 min-w-0 min-h-[44px]"
              >
                {done ? (
                  <CheckCircle2 className="w-5 h-5 text-[#42BFFF] shrink-0 mt-0.5" />
                ) : (
                  <Circle className="w-5 h-5 text-[#8B9BB4] shrink-0 mt-0.5" />
                )}
                <div className="min-w-0">
                  <p className={`text-sm font-medium ${done ? 'line-through text-[#8B9BB4]' : 'text-white'}`}>
                    {q.title}
                  </p>
                  <p className="text-xs text-[#8B9BB4]">{q.description}</p>
                </div>
              </button>
              <div className="flex items-center gap-2 shrink-0">
                <span className="font-mono-tabular text-xs text-[#91E8FF]">+{q.xpReward} XP</span>
                {!q.id.startsWith('dq_') && (
                  <button
                    type="button"
                    onClick={() => void deleteQuestOrTask(q.id)}
                    className="min-w-[36px] min-h-[36px] flex items-center justify-center text-[#8B9BB4] hover:text-rose-400"
                    aria-label="Delete custom quest"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </section>

      <form onSubmit={(e) => void handleAddCustomQuest(e)} className="arise-glass rounded-2xl p-5 space-y-3">
        <h2 className="font-display text-base font-semibold text-white">Create Custom Quest</h2>
        <input
          type="text"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Quest title (e.g., Read 20 pages without distractions)"
          className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
        />
        <div className="flex items-center gap-3">
          <select
            value={xpReward}
            onChange={(e) => setXpReward(Number(e.target.value))}
            className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
          >
            <option value={50}>+50 XP (Light)</option>
            <option value={100}>+100 XP (Standard)</option>
            <option value={150}>+150 XP (Challenging)</option>
          </select>
          <button
            type="submit"
            className="flex-1 min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs flex items-center justify-center gap-1.5"
          >
            <Plus className="w-4 h-4" />
            <span>Add Quest</span>
          </button>
        </div>
      </form>
    </div>
  );
};

export const TasksScreen: React.FC = () => {
  const { quests, createQuestOrTask, updateQuestOrTask, toggleQuestCompletion, deleteQuestOrTask, setScreen } =
    useArise();
  const [view, setView] = useState<'active' | 'weekly' | 'completed'>('active');
  const [editing, setEditing] = useState<QuestTask | null>(null);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('Study');
  const [priority, setPriority] = useState<QuestTask['priority']>('medium');
  const [dueDate, setDueDate] = useState(getTodayDateKey());
  const [recurring, setRecurring] = useState<QuestTask['recurring']>('none');

  const tasks = quests.filter((q) => q.kind === 'task');
  const visibleTasks = tasks.filter((t) => {
    if (view === 'completed') return t.status === 'completed';
    if (view === 'weekly') return t.status === 'active' && (t.recurring === 'weekly' || t.dueDate >= getTodayDateKey());
    return t.status === 'active';
  });

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    if (editing) {
      await updateQuestOrTask({
        ...editing,
        title: title.trim(),
        category,
        priority,
        dueDate,
        recurring,
      });
      setEditing(null);
    } else {
      const xpReward = priority === 'critical' ? 140 : priority === 'high' ? 110 : priority === 'medium' ? 80 : 50;
      await createQuestOrTask({
        title: title.trim(),
        description: '',
        kind: 'task',
        category,
        priority,
        dueDate,
        recurring,
        xpReward,
      });
    }
    setTitle('');
  };

  const startEdit = (t: QuestTask) => {
    setEditing(t);
    setTitle(t.title);
    setCategory(t.category);
    setPriority(t.priority);
    setDueDate(t.dueDate || getTodayDateKey());
    setRecurring(t.recurring);
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Task Manager</h1>
          <p className="text-xs text-[#8B9BB4]">Prioritized tasks, recurring habits &amp; XP rewards</p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('quests')}
          className="min-h-[44px] px-4 rounded-xl arise-glass text-xs font-medium text-[#91E8FF]"
        >
          Daily Quests
        </button>
      </div>

      <div className="flex items-center gap-1 p-1 rounded-xl bg-[#0D1320] border border-[#42BFFF]/15">
        {(
          [
            { id: 'active', label: 'Daily Active' },
            { id: 'weekly', label: 'Weekly View' },
            { id: 'completed', label: 'Completed' },
          ] as const
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setView(tab.id)}
            className={`flex-1 min-h-[40px] rounded-lg text-xs font-medium transition-colors ${
              view === tab.id ? 'bg-[#42BFFF]/20 text-[#91E8FF]' : 'text-[#8B9BB4]'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      <form onSubmit={(e) => void handleSubmit(e)} className="arise-glass rounded-2xl p-5 space-y-3">
        <h2 className="font-display text-base font-semibold text-white">
          {editing ? 'Edit Task' : 'New Task'}
        </h2>
        <input
          type="text"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Task title..."
          className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
        />
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
          >
            <option>Study</option>
            <option>Workspace</option>
            <option>Health</option>
            <option>Training</option>
            <option>Personal</option>
          </select>
          <select
            value={priority}
            onChange={(e) => setPriority(e.target.value as QuestTask['priority'])}
            className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
          >
            <option value="low">Low Priority</option>
            <option value="medium">Medium Priority</option>
            <option value="high">High Priority</option>
            <option value="critical">Critical</option>
          </select>
          <input
            type="date"
            value={dueDate}
            onChange={(e) => setDueDate(e.target.value)}
            className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
          />
          <select
            value={recurring}
            onChange={(e) => setRecurring(e.target.value as QuestTask['recurring'])}
            className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
          >
            <option value="none">One-time</option>
            <option value="daily">Daily</option>
            <option value="weekly">Weekly</option>
          </select>
        </div>
        <div className="flex gap-2">
          <button
            type="submit"
            className="flex-1 min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs"
          >
            {editing ? 'Update Task' : 'Create Task'}
          </button>
          {editing && (
            <button
              type="button"
              onClick={() => {
                setEditing(null);
                setTitle('');
              }}
              className="min-h-[44px] px-4 rounded-xl arise-glass text-xs text-[#8B9BB4]"
            >
              Cancel
            </button>
          )}
        </div>
      </form>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        {visibleTasks.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">No tasks in this view.</p>
        ) : (
          <div className="divide-y divide-[#42BFFF]/10">
            {visibleTasks.map((t) => {
              const done = t.status === 'completed';
              return (
                <div key={t.id} className="py-3 flex items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => void toggleQuestCompletion(t.id)}
                    className="flex items-start gap-3 text-left flex-1 min-w-0 min-h-[44px]"
                  >
                    {done ? (
                      <CheckCircle2 className="w-5 h-5 text-[#42BFFF] shrink-0 mt-0.5" />
                    ) : (
                      <Circle className="w-5 h-5 text-[#8B9BB4] shrink-0 mt-0.5" />
                    )}
                    <div className="min-w-0">
                      <p className={`text-sm font-medium ${done ? 'line-through text-[#8B9BB4]' : 'text-white'}`}>
                        {t.title}
                      </p>
                      <p className="text-[11px] text-[#8B9BB4]">
                        {t.category} · {t.priority} · {t.dueDate}
                        {t.recurring !== 'none' ? ` · ${t.recurring}` : ''}
                      </p>
                    </div>
                  </button>
                  <div className="flex items-center gap-1 shrink-0">
                    <span className="font-mono-tabular text-xs text-[#91E8FF] mr-1">+{t.xpReward}</span>
                    {!done && (
                      <button
                        type="button"
                        onClick={() => startEdit(t)}
                        className="min-w-[38px] min-h-[38px] flex items-center justify-center text-[#8B9BB4] hover:text-white"
                        aria-label="Edit task"
                      >
                        <Edit3 className="w-4 h-4" />
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => void deleteQuestOrTask(t.id)}
                      className="min-w-[38px] min-h-[38px] flex items-center justify-center text-[#8B9BB4] hover:text-rose-400"
                      aria-label="Delete task"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
};
