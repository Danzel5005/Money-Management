import { app } from "./dom.js";
import { currentBudget, ui } from "./store.js";
import { walletStack } from "./ui.js";

/**
 * "Dompet saya": the collapsed stack fans open into one card per dompet.
 *
 * The markup is rebuilt from the same `walletStack()` the page renderer uses, so
 * the fan can never show different numbers than the collapsed card. Only the
 * cards that already exist are reused; nothing is fetched or recomputed here.
 */

function walletStackElement(expanded) {
  const template = document.createElement("template");
  template.innerHTML = walletStack({
    allWallets: currentBudget().wallets,
    homeWalletId: ui.homeWalletId,
    showWalletBalances: expanded,
  });
  return template.content.querySelector(".wallet-stack");
}

function copyElement(target, source) {
  for (const attribute of [...target.attributes]) target.removeAttribute(attribute.name);
  for (const attribute of source.attributes) target.setAttribute(attribute.name, attribute.value);
  target.replaceChildren(...[...source.childNodes].map((node) => node.cloneNode(true)));
}

export function expandWalletStack() {
  const section = app.querySelector("[data-wallet-stack-section]");
  const stack = section?.querySelector("[data-wallet-stack]");
  if (!stack || stack.classList.contains("is-expanded")) return;
  const nextStack = walletStackElement(true);
  const nextCards = [...nextStack.querySelectorAll(".wallet-card")];
  const currentCard = stack.querySelector(".wallet-card");
  if (!nextCards.length || !currentCard) return;

  copyElement(currentCard, nextCards[0]);
  const enteringCards = nextCards.slice(1).map((card) => {
    card.classList.add("wallet-card-entering");
    return card;
  });
  const peeks = [...nextStack.querySelectorAll(".wallet-peek")];
  stack.replaceChildren(currentCard, ...enteringCards, ...peeks);
  stack.classList.remove("is-stacked");
  stack.classList.add("is-expanding");
  ui.showWalletBalances = true;
  stack.getBoundingClientRect();
  requestAnimationFrame(() => {
    stack.classList.add("is-expanded");
    stack.classList.remove("is-expanding");
    stack.querySelectorAll(".wallet-card-entering").forEach((card) => card.classList.remove("wallet-card-entering"));
  });
}

export function collapseWalletStack(walletId = ui.homeWalletId === "all" ? currentBudget().wallets[0]?.id : ui.homeWalletId) {
  const section = app.querySelector("[data-wallet-stack-section]");
  const stack = section?.querySelector("[data-wallet-stack]");
  if (!stack || !stack.classList.contains("is-expanded")) return;
  const nextStack = walletStackElement(false);
  const nextCard = nextStack.querySelector(`.wallet-card[data-id="${CSS.escape(walletId)}"]`) || nextStack.querySelector(".wallet-card");
  const currentCard = stack.querySelector(`.wallet-card[data-id="${CSS.escape(walletId)}"]`) || stack.querySelector(".wallet-card");
  if (!nextCard || !currentCard) return;

  const index = [...stack.querySelectorAll(".wallet-card")].indexOf(currentCard);
  copyElement(currentCard, nextCard);
  currentCard.style.transition = "none";
  currentCard.style.transform = `translateY(${16 + index * 76 - 30}px)`;
  currentCard.getBoundingClientRect();
  const peeks = [...nextStack.querySelectorAll(".wallet-peek")];
  stack.replaceChildren(currentCard, ...peeks);
  stack.classList.remove("is-expanded", "is-expanding");
  if (currentBudget().wallets.length > 1) stack.classList.add("is-stacked");
  else stack.classList.remove("is-stacked");
  ui.showWalletBalances = false;
  requestAnimationFrame(() => {
    currentCard.style.transition = "";
    currentCard.style.transform = "";
  });
}
