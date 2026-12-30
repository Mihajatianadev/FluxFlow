<?php

namespace App\Controllers;

use App\Db;
use Flight;

class Inscription
{
    public function index(array $erreurs = [], string $identifiant = ''): void
    {
        if (api()) {
            repondre(['erreurs' => $erreurs]);

            return;
        }
        Flight::render('inscription', ['erreurs' => $erreurs, 'identifiant' => $identifiant], 'contenu');
        Flight::render('layout', ['titre' => 'Inscription']);
    }

    public function valider(): void
    {
        $lire        = static fn (string $n) => is_string($_POST[$n] ?? null) ? $_POST[$n] : '';
        $identifiant = trim($lire('identifiant'));
        $motDePasse  = $lire('mot_de_passe');
        $erreurs     = [];
        if (trop_d_essais('inscription')) {
            $this->index(['Trop d\'essais. Patientez une minute.']);

            return;
        }
        if (! preg_match('/^[A-Za-z0-9_.-]{3,50}$/', $identifiant)) {
            $erreurs[] = 'Identifiant : 3 à 50 lettres, chiffres, point, - ou _.';
        } elseif (Db::executer('SELECT 1 FROM devflow_utilisateur WHERE identifiant = ?', [$identifiant])->fetchColumn()) {
            $erreurs[] = 'Cet identifiant est déjà pris.';
        }
        if (strlen($motDePasse) < 6 || strlen($motDePasse) > 72) {
            $erreurs[] = 'Mot de passe : 6 à 72 caractères.';
        }
        if ($motDePasse !== $lire('confirmation')) {
            $erreurs[] = 'Les deux mots de passe sont différents.';
        }
        if ($erreurs !== []) {
            $this->index($erreurs, $identifiant);

            return;
        }
        Db::executer('INSERT INTO devflow_utilisateur (identifiant, mot_de_passe) VALUES (?, ?)',
            [$identifiant, password_hash($motDePasse, PASSWORD_DEFAULT)]);
        session_regenerate_id(true);
        $_SESSION['utilisateur'] = $identifiant;
        api() ? repondre([]) : Flight::redirect('/');
    }
}
