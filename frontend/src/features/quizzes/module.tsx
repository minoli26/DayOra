import { BrainCircuit, MessageCircleQuestion } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ModuleQuizzesTab } from './components/ModuleQuizzesTab';
import { lazyPage } from '@/app/lazyPage';

/** E12 Study - AI quizzes and "Ask my notes" from lecture materials (RAG). */
const quizzesModule: FeatureModule = {
  id: 'quizzes',
  routes: [
    { path: 'quizzes', element: lazyPage(() => import('./pages/QuizzesPage'), 'QuizzesPage') },
    { path: 'quizzes/:id', element: lazyPage(() => import('./pages/TakeQuizPage'), 'TakeQuizPage') },
    { path: 'quiz-results/:id', element: lazyPage(() => import('./pages/QuizResultPage'), 'QuizResultPage') },
    { path: 'ask-notes', element: lazyPage(() => import('./pages/AskNotesPage'), 'AskNotesPage') },
  ],
  nav: [
    { to: '/quizzes', label: 'Quizzes', description: 'Practise with questions from your notes', icon: BrainCircuit, order: 226, section: 'study' },
    { to: '/ask-notes', label: 'Ask my notes', description: 'Answers from your lecture files, with pages', icon: MessageCircleQuestion, order: 227, section: 'study' },
  ],
  slots: { 'study.module.tabs': [{ id: 'quizzes', label: 'Quizzes', order: 35, component: ModuleQuizzesTab }] },
};

export default quizzesModule;
