<?php

namespace App\Controllers;

use App\Db;
use DateTime;
use Flight;
use PDOException;

/** Liste, ajout, modification et suppression, communs à toutes les tables. */
abstract class CrudController
{
    protected string $modele;
    protected string $route;

    /** colonne => [type, obligatoire, unique, taille, modele] */
    protected array $champs = [];

    /** champ du formulaire => [modele, pivot, moi, autre] (relations plusieurs à plusieurs) */
    protected array $liens = [];

    public function index(): void
    {
        $modele = new $this->modele();
        $page   = max(1, (int) ($_GET['page'] ?? 1));
        $this->afficher('liste', $this->route, [
            'route'   => $this->route,
            'champs'  => $this->champs,
            'choix'   => $this->choix(false),
            'lignes'  => $modele->page($page, 20),
            'page'    => $page,
            'pages'   => (int) ceil($modele->compter() / 20),
        ]);
    }

    public function nouveau(): void
    {
        $this->formulaire(null, [], []);
    }

    public function modifier(string $id): void
    {
        $ligne = $this->trouver((int) $id);
        foreach ($this->liens as $nom => $lien) {
            $sql = 'SELECT ' . Db::nom($lien['autre']) . ' FROM ' . Db::nom($lien['pivot']) . ' WHERE ' . Db::nom($lien['moi']) . ' = ?';
            $ligne[$nom] = Db::executer($sql, [$id])->fetchAll(\PDO::FETCH_COLUMN);
        }
        $this->formulaire((int) $id, $ligne, []);
    }

    public function enregistrer(?string $id = null): void
    {
        $id = $id === null ? null : (int) $id;
        if ($id !== null) {
            $this->trouver($id);
        }
        $modele  = new $this->modele();
        $donnees = [];
        $erreurs = [];
        foreach ($this->champs as $nom => $champ) {
            $valeur = $_POST[$nom] ?? '';
            $valeur = is_string($valeur) ? trim($valeur) : '';
            if ($champ['type'] === 'booleen') {
                $donnees[$nom] = $valeur === '1' ? 1 : 0;
                continue;
            }
            if ($champ['type'] === 'decimal') {
                $valeur = str_replace(',', '.', $valeur);
            }
            $donnees[$nom] = $valeur;
            $erreur = $this->erreur($champ, $valeur);
            if ($erreur === null && $valeur !== '' && $champ['unique'] && $modele->existeDeja($nom, $valeur, $id)) {
                $erreur = 'cette valeur existe déjà.';
            }
            if ($erreur !== null) {
                $erreurs[] = "$nom : $erreur";
            }
        }

        $saisie = $donnees;
        foreach (array_keys($this->liens) as $nom) {
            $ids           = (array) ($_POST[$nom] ?? []);
            $saisie[$nom] = array_unique(array_filter($ids, static fn ($v) => is_string($v) && ctype_digit($v)));
        }
        if ($erreurs !== []) {
            $this->formulaire($id, $saisie, $erreurs);

            return;
        }

        foreach ($this->champs as $nom => $champ) {
            if ($donnees[$nom] === '' && ! $champ['obligatoire']) {
                $donnees[$nom] = null;
            } elseif ($champ['type'] === 'dateheure') {
                $donnees[$nom] = str_replace('T', ' ', $donnees[$nom]);
            }
        }

        Db::pdo()->beginTransaction();
        try {
            $cle = $id;
            if ($cle === null) {
                $cle = $modele->inserer($donnees);
            } else {
                $modele->modifier($cle, $donnees);
            }
            foreach ($this->liens as $nom => $lien) {
                Db::executer('DELETE FROM ' . Db::nom($lien['pivot']) . ' WHERE ' . Db::nom($lien['moi']) . ' = ?', [$cle]);
                foreach ($saisie[$nom] as $autre) {
                    Db::executer('INSERT INTO ' . Db::nom($lien['pivot']) . ' (' . Db::nom($lien['moi']) . ', '
                        . Db::nom($lien['autre']) . ') VALUES (?, ?)', [$cle, $autre]);
                }
            }
            Db::pdo()->commit();
        } catch (PDOException $e) {
            Db::pdo()->rollBack();
            error_log($e->getMessage());
            $this->formulaire($id, $saisie, ['La base a refusé ces valeurs.']);

            return;
        }

        $this->terminer('Enregistré.');
    }

    public function supprimer(string $id): void
    {
        $this->trouver((int) $id);
        try {
            (new $this->modele())->supprimer((int) $id);
            $this->terminer('Supprimé.');
        } catch (PDOException $e) {
            error_log($e->getMessage());
            $this->terminer('Suppression impossible : cette ligne est encore utilisée ailleurs.', true);
        }
    }

    private function erreur(array $champ, string $v): ?string
    {
        if ($v === '') {
            return $champ['obligatoire'] ? 'ce champ est obligatoire.' : null;
        }
        $date = static function (string $format) use ($v): bool {
            $d = DateTime::createFromFormat('!' . $format, $v);

            return $d !== false && $d->format($format) === $v;
        };

        return match ($champ['type']) {
            'entier'    => preg_match('/^-?\d{1,9}$/', $v) ? null : 'il faut un nombre entier.',
            'decimal'   => preg_match('/^-?\d+(\.\d+)?$/', $v) ? null : 'il faut un nombre.',
            'choix'     => ctype_digit($v) ? null : 'choix invalide.',
            'date'      => $date('Y-m-d') ? null : 'date invalide.',
            'dateheure' => $date('Y-m-d\TH:i') || $date('Y-m-d\TH:i:s') ? null : 'date et heure invalides.',
            'texte'     => mb_strlen($v) <= $champ['taille'] ? null : "{$champ['taille']} caractères au plus.",
            default     => null,
        };
    }

    private function trouver(int $id): array
    {
        $ligne = (new $this->modele())->trouver($id);
        if ($ligne === null) {
            http_response_code(404);
            exit('Ligne introuvable.');
        }

        return $ligne;
    }

    private function choix(bool $avecLiens): array
    {
        $choix = [];
        foreach ($this->champs as $nom => $champ) {
            if ($champ['type'] === 'choix') {
                $choix[$nom] = (new $champ['modele']())->options();
            }
        }
        foreach ($avecLiens ? $this->liens : [] as $nom => $lien) {
            $choix[$nom] = (new $lien['modele']())->options();
        }

        return $choix;
    }

    private function formulaire(?int $id, array $valeurs, array $erreurs): void
    {
        $this->afficher('formulaire', ($id === null ? 'Ajouter : ' : 'Modifier : ') . $this->route, [
            'route'   => $this->route,
            'champs'  => $this->champs,
            'liens'   => $this->liens,
            'choix'   => $this->choix(true),
            'id'      => $id,
            'valeurs' => $valeurs,
            'erreurs' => $erreurs,
        ]);
    }

    private function terminer(string $texte, bool $erreur = false): void
    {
        if (api()) {
            repondre($erreur ? ['erreurs' => [$texte]] : ['message' => $texte], $erreur ? 409 : 200);

            return;
        }
        $_SESSION[$erreur ? 'erreur' : 'message'] = $texte;
        Flight::redirect('/' . $this->route);
    }

    private function afficher(string $vue, string $titre, array $donnees): void
    {
        if (api()) {
            // Des objets même vides : JavaScript distingue {} et [].
            foreach (['champs', 'choix', 'liens', 'valeurs'] as $cle) {
                if (isset($donnees[$cle])) {
                    $donnees[$cle] = (object) $donnees[$cle];
                }
            }
            repondre($donnees);

            return;
        }
        Flight::render('crud/' . $vue, $donnees, 'contenu');
        Flight::render('layout', ['titre' => $titre]);
    }
}
