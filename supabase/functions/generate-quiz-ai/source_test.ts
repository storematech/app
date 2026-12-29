import { isAdministrative, validFigure } from "./source.ts";

Deno.test("exclude exam logistics and retain academic time problems", () => {
  for (const text of [
    "How long is the exam?", "What is the duration of this paper?",
    "What is the min of exam?", "What is the total time allowed for the quiz?",
    "How many questions are in this test?", "How many marks are allotted for the exam?",
  ]) {
    if (!isAdministrative(text)) throw Error(text);
  }
  for (const text of [
    "How far does a train travel in 30 minutes at 60 km/h?",
    "What is the half-life of a sample that halves in 30 minutes?",
    "A student completes 20 questions in a 30 minute exam. Calculate the average time per question.",
    "Which test identifies starch?",
  ]) {
    if (isAdministrative(text)) throw Error(text);
  }
});

Deno.test("figure locations require a valid photo index and bounded, ordered crop", () => {
  const figure = { page: 2, bounds: [100, 150, 600, 750] };
  if (!validFigure(figure, 0) || !validFigure(figure, 2) || validFigure(figure, 1)) throw Error("page");
  for (const bounds of [[0,0,1000,1000], [300,0,200,400], [-1,0,600,500], [1,2,3]]) {
    if (validFigure({ ...figure, bounds }, 2)) throw Error("bounds");
  }
});
