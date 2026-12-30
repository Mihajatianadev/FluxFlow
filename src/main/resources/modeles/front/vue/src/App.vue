<script setup>
import { onMounted, ref } from 'vue'
import { afficher, api, preparer, typeSaisie } from './api.js'

const menu = ref(null) // tables, utilisateur, connexion, inscription
const page = ref('accueil') // accueil, liste, formulaire, connexion, inscription
const liste = ref(null)
const form = ref(null)
const valeurs = ref({})
const compte = ref({})
const erreurs = ref([])
const message = ref('')

async function accueil() {
  const r = await api('')
  if (r.statut === 401) return aller('connexion')
  menu.value = r
  aller('accueil')
}

function aller(nom) {
  page.value = nom
  erreurs.value = []
  message.value = ''
  compte.value = { identifiant: '', mot_de_passe: '', confirmation: '' }
}

async function ouvrir(table, numero = 1) {
  const r = await api(table + '?page=' + numero)
  if (r.statut === 401) return aller('connexion')
  liste.value = r
  aller('liste')
}

async function editer(table, id) {
  const r = await api(table + (id ? '/' + id + '/modifier' : '/nouveau'))
  form.value = r
  valeurs.value = preparer(r)
  aller('formulaire')
}

async function enregistrer() {
  const { route, id } = form.value
  const r = await api(id ? route + '/' + id : route, valeurs.value)
  if (r.erreurs?.length) return (erreurs.value = r.erreurs)
  await ouvrir(route)
  message.value = r.message
}

async function supprimer(id) {
  if (!confirm('Supprimer cette ligne ?')) return
  const route = liste.value.route
  const r = await api(route + '/' + id + '/supprimer', {})
  await ouvrir(route)
  if (r.erreurs?.length) erreurs.value = r.erreurs
  else message.value = r.message
}

async function identifier() {
  const r = await api(page.value, compte.value)
  if (r.erreurs?.length) return (erreurs.value = r.erreurs)
  accueil()
}

async function quitter() {
  await api('deconnexion', {})
  menu.value = null
  await api('connexion') // nouveau jeton
  aller('connexion')
}

onMounted(async () => {
  const r = await api('connexion')
  if (r.statut === 404) return accueil()
  menu.value = { tables: [], inscription: r.inscription }
  accueil()
})
</script>

<template>
  <nav v-if="menu">
    <a @click="accueil">Accueil</a>
    <a v-for="t in menu.tables" :key="t" @click="ouvrir(t)">{{ t }}</a>
    <button v-if="menu.utilisateur" @click="quitter">Déconnexion ({{ menu.utilisateur }})</button>
  </nav>
  <main>
    <p v-if="message" class="ok">{{ message }}</p>
    <p v-for="e in erreurs" :key="e" class="erreur">{{ e }}</p>

    <template v-if="page === 'accueil' && menu">
      <h1>Accueil</h1>
      <ul><li v-for="t in menu.tables" :key="t"><a href="#" @click.prevent="ouvrir(t)">{{ t }}</a></li></ul>
    </template>

    <form v-if="page === 'connexion' || page === 'inscription'" @submit.prevent="identifier">
      <h1>{{ page === 'connexion' ? 'Connexion' : 'Inscription' }}</h1>
      <label>Identifiant</label><input v-model="compte.identifiant" required>
      <label>Mot de passe</label><input v-model="compte.mot_de_passe" type="password" required>
      <template v-if="page === 'inscription'">
        <label>Confirmer le mot de passe</label><input v-model="compte.confirmation" type="password" required>
      </template>
      <p>
        <button>{{ page === 'connexion' ? 'Se connecter' : 'Créer mon compte' }}</button>
        <a v-if="page === 'connexion' && menu?.inscription" href="#" @click.prevent="aller('inscription')">Créer un compte</a>
        <a v-if="page === 'inscription'" href="#" @click.prevent="aller('connexion')">J'ai déjà un compte</a>
      </p>
    </form>

    <template v-if="page === 'liste'">
      <h1>{{ liste.route }}</h1>
      <p><button @click="editer(liste.route)">Ajouter</button></p>
      <table>
        <tbody>
        <tr><th>id</th><th v-for="(c, nom) in liste.champs" :key="nom">{{ nom }}</th><th>Actions</th></tr>
        <tr v-for="l in liste.lignes" :key="l.id">
          <td>{{ l.id }}</td>
          <td v-for="(c, nom) in liste.champs" :key="nom">{{ afficher(c, l[nom], liste.choix[nom]) }}</td>
          <td><button @click="editer(liste.route, l.id)">Modifier</button><button @click="supprimer(l.id)">Supprimer</button></td>
        </tr>
        </tbody>
      </table>
      <button v-for="n in (liste.pages > 1 ? liste.pages : 0)" :key="n" @click="ouvrir(liste.route, n)">{{ n }}</button>
    </template>

    <form v-if="page === 'formulaire'" @submit.prevent="enregistrer">
      <h1>{{ form.id ? 'Modifier' : 'Ajouter' }} : {{ form.route }}</h1>
      <template v-for="(c, nom) in form.champs" :key="nom">
        <label>{{ nom }}</label>
        <input v-if="c.type === 'booleen'" v-model="valeurs[nom]" type="checkbox" true-value="1" false-value="0">
        <textarea v-else-if="c.type === 'long'" v-model="valeurs[nom]" rows="5" :required="c.obligatoire"></textarea>
        <select v-else-if="c.type === 'choix'" v-model="valeurs[nom]" :required="c.obligatoire">
          <option value="">— choisir —</option>
          <option v-for="(texte, cle) in form.choix[nom]" :key="cle" :value="cle">{{ texte }}</option>
        </select>
        <input v-else v-model="valeurs[nom]" :type="typeSaisie(c.type) === 'number' ? 'text' : typeSaisie(c.type)" :required="c.obligatoire">
      </template>
      <fieldset v-for="(lien, nom) in form.liens" :key="nom">
        <legend>{{ nom.slice(6) }}</legend>
        <label v-for="(texte, cle) in form.choix[nom]" :key="cle"><input v-model="valeurs[nom]" type="checkbox" :value="cle"> {{ texte }}</label>
      </fieldset>
      <p><button>Enregistrer</button><button type="button" @click="ouvrir(form.route)">Annuler</button></p>
    </form>
  </main>
</template>
