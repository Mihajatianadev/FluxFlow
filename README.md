# FluxFlow

**Démarrez un projet web en quatre étapes.** Vous décrivez vos tables, vous cochez vos conventions, et FluxFlow fabrique un projet qui fonctionne : pages de liste et de formulaire, connexion, inscription, base de données et `lancer.bat`.

## [⬇ Télécharger FluxFlow pour Windows](../../releases/latest)

1. Téléchargez `FluxFlow-windows.zip` dans la dernière version.
2. Décompressez-le où vous voulez.
3. Lancez `FluxFlow\FluxFlow.exe`.

Java est déjà inclus. L'exécutable n'est pas signé : si Windows affiche « Windows a protégé votre ordinateur », cliquez sur **Informations complémentaires**, puis **Exécuter quand même**.

![Écran « Nouveau projet »](docs/projet.png)

## Ce que FluxFlow fabrique

| Technologie | Affichage |
|---|---|
| CodeIgniter 4 | pages PHP, Vue ou React |
| Flight | pages PHP, Vue ou React |
| Java simple | console |
| Servlet (Tomcat) | JSP ou Thymeleaf |
| Spring Boot | JSP ou Thymeleaf |

- **Bases de données :** MariaDB / MySQL, PostgreSQL ou SQLite, nouvelle ou existante.
- **Conventions à cocher :** page de connexion, page d'inscription, premier compte.
- **Relations :** « 1 → plusieurs » et « plusieurs ↔ plusieurs ».

![Écran « Base de données »](docs/base.png)

## Ce qu'il faut sur le poste

Windows 10 ou 11 avec Microsoft Edge. Ensuite, selon le projet choisi (FluxFlow détecte les chemins dans **Réglages**) :

| Pour | Outils |
|---|---|
| CodeIgniter, Flight | PHP, Composer |
| Vue, React | Node.js, en plus de PHP |
| Java simple | JDK |
| Servlet | JDK 17 ou plus, Maven, Tomcat, PHP (pour préparer la base) |
| Spring Boot | JDK 17 ou plus, Maven, PHP (pour préparer la base) |

La première création d'un projet demande Internet (Composer, npm ou Maven).

## Utiliser un projet créé

Ouvrez son dossier et double-cliquez sur `lancer.bat` pour démarrer le site, `arreter.bat` pour l'arrêter. Vos commandes personnelles vont dans `lancer.local.bat`, que FluxFlow ne remplace jamais.

## Compiler soi-même

Il faut un JDK 17 ou plus, Maven et Node.js.

```bat
.\construire.bat
```

Le résultat est dans `build\FluxFlow`. Si votre JDK n'est pas trouvé, indiquez-le avant : `set DEVFLOW_JDK=C:\chemin\du\jdk`.

| Dossier | Contenu |
|---|---|
| `src/main/java` | le moteur qui génère les projets et le petit serveur local |
| `src/main/resources/modeles` | les modèles des projets générés |
| `interface` | l'interface, écrite avec Svelte |

FluxFlow n'écoute que sur votre poste (`127.0.0.1`) et ses réglages sont dans `%APPDATA%\FluxFlow`. Les mots de passe saisis pour la base ne sont pas enregistrés dans FluxFlow ; un projet généré garde le sien dans un fichier de configuration ignoré par Git.

## Publier une nouvelle version

```bash
git tag v0.2.1
git push origin v0.2.1
```

GitHub construit alors l'exécutable et l'ajoute aux versions à télécharger.

## Crédits

**Conception, direction artistique et identité flux : Mihajatiana.**

Développé avec l'aide de [Claude Code](https://claude.com/claude-code).

- Police [Urbanist](https://github.com/coreyhu/Urbanist), sous licence [SIL OFL 1.1](licences/Urbanist-OFL.txt).
- Interface : [Svelte](https://svelte.dev) et [Vite](https://vite.dev).
- Les titres utilisent Helvetica Now Display si elle est installée sur le poste ; elle n'est pas distribuée avec FluxFlow.
- CodeIgniter, Flight, Spring Boot, Tomcat, Thymeleaf, Vue et React appartiennent à leurs auteurs.
