/* Landing page: language switch (Darija / French) and the signup form. */
{
const $ = (s) => document.querySelector(s);

/* The page is written in Darija; this is the French for every element marked data-i18n. */
const FR = {
  brand: "Assas",
  nav_game: "Le jeu",
  hero_1: "Le jeu,",
  hero_2: "après les devoirs.",
  lead: "Assas, le gardien, se tient devant les applications de votre enfant. Pour entrer, il doit répondre à des questions de son niveau scolaire.",
  cta_signup: "Laisser mon numéro",
  cta_try: "Essayer le gardien",
  status: "L'application est encore en test, sur Android. Laissez votre numéro et nous vous écrirons quand elle sera prête.",
  art: "Assas, un robot en djellaba, debout devant une porte verte, la nuit",
  how_title: "Comment ça marche",
  s1_t: "Vous choisissez les applications",
  s1_b: "Vidéos, jeux, messagerie. C'est vous qui décidez lesquelles sont verrouillées.",
  s2_t: "Le gardien pose des questions",
  s2_b: "Quand l'enfant en ouvre une, le gardien arrive avec des questions de sa classe : maths, français, arabe, sciences.",
  s3_t: "Il gagne un peu de jeu",
  s3_b: "S'il répond juste, l'application s'ouvre un quart d'heure, puis se referme seule. Et vous voyez où il se trompe.",
  f1: "En darija, en français et en anglais",
  f4: "L'heure du dodo : la porte reste fermée jusqu'au matin",
  f5: "Avec votre code, vous donnez des minutes en plus à la porte",
  f2: "Tout reste sur le téléphone, sans compte",
  f3: "De la 1re année primaire à la 3e année collège",
  play_title: "Saurez-vous convaincre le gardien ?",
  play_body: "Avant de le confier à votre enfant, essayez-le. Trois portes, un gardien têtu. Parlez-lui en darija et voyez s'il vous ouvre.",
  play_cta: "Jouer",
  su_title: "Laissez votre numéro",
  su_why: "L'application est encore en test. Laissez votre numéro : quand elle sera prête, vous recevrez un seul message avec le lien. Rien d'autre.",
  su_phone: "Numéro de téléphone",
  su_grade: "La classe de votre enfant (facultatif)",
  g_none: "Je préfère ne pas le dire",
  g_p1: "1re année primaire",
  g_p2: "2e année primaire",
  g_p3: "3e année primaire",
  g_p4: "4e année primaire",
  g_p5: "5e année primaire",
  g_p6: "6e année primaire",
  g_c1: "1re année collège",
  g_c2: "2e année collège",
  g_c3: "3e année collège",
  su_consent: "J'accepte que mon numéro soit conservé pour me prévenir quand Assas sera prêt.",
  su_send: "M'inscrire",
  su_privacy: "Ce que nous faisons de votre numéro",
  faq_title: "Les questions des parents",
  q1: "Combien ça coûte ?",
  a1: "Le test est gratuit. Si l'application devient payante, le prix vous sera annoncé avant tout paiement.",
  q2: "Est-ce que ça marche sur iPhone ?",
  a2: "Pour l'instant, seulement sur Android.",
  q3: "Est-ce qu'il lit les messages de mon enfant ?",
  a3: "Non. Il connaît seulement le nom de l'application qui s'ouvre, pour savoir quand intervenir. Il ne lit ni l'écran ni les messages, et n'envoie rien hors du téléphone.",
  q4: "Mon enfant peut-il le contourner ?",
  a4: "Aucune application ne bloque tout. Assas demande le code des parents avant les Réglages et avant la désinstallation, ce qui arrête la plupart des tentatives.",
  q5: "D'où viennent les questions ?",
  a5: "Le calcul est généré selon la classe. Les questions de français, d'arabe et de sciences sont écrites à la main et n'ont pas encore été relues par un enseignant : c'est une version de test.",
  foot_privacy: "Confidentialité",
};

const MESSAGES = {
  ar: {
    ok: "صافي، تسجلتي. غادي نصيفطو ليك ميساج ملي يوجد العساس.",
    already: "هاد النمرة ديجا مسجلة عندنا. غادي نعلموك ملي يوجد.",
    invalid_phone: "النمرة ماشي صحيحة. كتبها بحال 0612345678.",
    consent_required: "خاصك توافق باش نحتفظو بالنمرة.",
    rate_limited: "بزاف ديال المحاولات. عاود من بعد شوية.",
    failed: "وقع مشكل وما تسجلاتش النمرة. عاود من بعد.",
    sending: "كنسجلو…",
    title: "العساس: اللعب من بعد القراية",
    toggle: "Français",
  },
  fr: {
    ok: "C'est noté. Vous recevrez un message quand Assas sera prêt.",
    already: "Ce numéro est déjà inscrit. Nous vous préviendrons.",
    invalid_phone: "Ce numéro n'est pas valide. Écrivez-le comme 0612345678.",
    consent_required: "Cochez la case pour que nous puissions conserver le numéro.",
    rate_limited: "Trop d'essais. Réessayez dans un moment.",
    failed: "Un problème est survenu et le numéro n'a pas été enregistré. Réessayez plus tard.",
    sending: "Inscription…",
    title: "Assas : le jeu, après les devoirs",
    toggle: "الدارجة",
  },
};

/* ---------- language ---------- */
const nodes = [...document.querySelectorAll("[data-i18n]")];
const AR = Object.fromEntries(nodes.map((n) => [n.dataset.i18n, n.textContent]));
let feedback;
let lang = "ar";

function setLang(next) {
  lang = next === "fr" ? "fr" : "ar";
  const dict = lang === "fr" ? FR : AR;
  for (const n of nodes) n.textContent = dict[n.dataset.i18n] ?? AR[n.dataset.i18n];
  document.documentElement.lang = lang === "fr" ? "fr" : "ary";
  document.documentElement.dir = lang === "fr" ? "ltr" : "rtl";
  const pending = $("#signup-form button:disabled");
  if (pending) pending.textContent = MESSAGES[lang].sending;
  if (feedback) tell(...feedback);
  document.title = MESSAGES[lang].title;
  const toggle = $("#lang");
  toggle.textContent = MESSAGES[lang].toggle;
  toggle.setAttribute("lang", lang === "fr" ? "ary" : "fr");
  try { localStorage.setItem("assas.lang", lang); } catch {}
}

$("#lang").onclick = () => setLang(lang === "fr" ? "ar" : "fr");

let wanted = new URLSearchParams(location.search).get("lang");
if (!wanted) { try { wanted = localStorage.getItem("assas.lang"); } catch {} }
if (!wanted && !/^ar/i.test(navigator.language || "") && /^fr/i.test(navigator.language || "")) wanted = "fr";
if (wanted === "fr") setLang("fr");

/* ---------- stars in the hero ---------- */
$("#h-stars").innerHTML = Array.from({ length: 44 }, (_, i) =>
  `<circle class="star" cx="${((i + 1) * 0.7548777 % 1) * 1600}" cy="${((i + 1) * 0.5698403 % 1) * 290}" r="${1.1 + (i % 3) * 0.5}"/>`).join("");

/* ---------- signup ---------- */
const form = $("#signup-form"), msg = $("#msg"), button = form.querySelector("button");

function tell(key, good = false) {
  feedback = [key, good];
  msg.hidden = false;
  msg.className = "msg " + (good ? "ok" : "bad");
  msg.textContent = MESSAGES[lang][key] ?? MESSAGES[lang].failed;
}

form.addEventListener("input", () => {
  feedback = null;
  msg.hidden = true;
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  if (button.disabled) return;
  const phone = $("#phone").value.trim();
  if (!phone) { tell("invalid_phone"); $("#phone").focus(); return; }
  if (!$("#consent").checked) { tell("consent_required"); $("#consent").focus(); return; }

  const fields = [...form.querySelectorAll("input, select")];
  for (const field of fields) field.disabled = true;
  button.disabled = true;
  button.textContent = MESSAGES[lang].sending;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 15000);
  try {
    const response = await fetch("/api/signup", {
      signal: controller.signal,
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ phone, grade: $("#grade").value, lang, consent: true }),
    });
    const body = await response.json().catch(() => ({}));
    if (response.ok && body.ok) {
      tell(body.already ? "already" : "ok", true);
      form.reset();
    } else {
      tell(body.error);
      if (body.error === "invalid_phone") queueMicrotask(() => $("#phone").focus());
      if (body.error === "consent_required") queueMicrotask(() => $("#consent").focus());
    }
  } catch {
    tell("failed");
  } finally {
    clearTimeout(timer);
    for (const field of fields) field.disabled = false;
    button.disabled = false;
    button.textContent = lang === "fr" ? FR.su_send : AR.su_send;
  }
});
}
