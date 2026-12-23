import { BrainCircuit, MessageCircleQuestion } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { QuizzesPage } from './pages/QuizzesPage';
import { TakeQuizPage } from './pages/TakeQuizPage';
import { QuizResultPage } from './pages/QuizResultPage';
import { AskNotesPage } from './pages/AskNotesPage';
import { ModuleQuizzesTab } from './components/ModuleQuizzesTab';

/** E12 Study - AI quizzes and "Ask my notes" from lecture materials (RAG). */
const quizzesModule: FeatureModule = {
  id: 'quizzes',
  routes: [
    { path: 'quizzes', element: <QuizzesPage /> },
    { path: 'quizzes/:id', element: <TakeQuizPage /> },
    { path: 'quiz-results/:id', element: <QuizResultPage /> },
    { path: 'ask-notes', element: <AskNotesPage /> },
  ],
  nav: [
    { to: '/quizzes', label: 'Quizzes', description: 'Practise with questions from your notes', icon: BrainCircuit, order: 226, section: 'study' },
    { to: '/ask-notes', label: 'Ask my notes', description: 'Answers from your lecture files, with pages', icon: MessageCircleQuestion, order: 227, section: 'study' },
  ],
  slots: { 'study.module.tabs': [{ id: 'quizzes', label: 'Quizzes', order: 35, component: ModuleQuizzesTab }] },
};

export default quizzesModule;
