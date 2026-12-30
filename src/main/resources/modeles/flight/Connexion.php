<?php

namespace App\Controllers;

use App\Db;
use Flight;

class Connexion
{
    public function index(?string $erreur = null): void
    {
        $config = require dirname(__DIR__) . '/config.php';
        if (api()) {
            repondre(['erreurs' => $erreur === null ? [] : [$erreur], 'inscription' => $config['inscription']]);

            return;
        }
        Flight::render('connexion', ['erreur' => $erreur, 'inscription' => $config['inscription']], 'contenu');
        Flight::render('layout', ['titre' => 'Connexion']);
    }

    public function valider(): void
    {
        if (trop_d_essais('connexion')) {
            $this->index('Trop d\'essais. Patientez une minute.');

            return;
        }
        $identifiant = is_string($_POST['identifiant'] ?? null) ? $_POST['identifiant'] : '';
        $motDePasse  = is_string($_POST['mot_de_passe'] ?? null) ? $_POST['mot_de_passe'] : '';
        $compte      = Db::executer('SELECT * FROM devflow_utilisateur WHERE identifiant = ?', [$identifiant])->fetch();

        if (! $compte || ! password_verify($motDePasse, $compte['mot_de_passe'])) {
            $this->index('Identifiant ou mot de passe incorrect.');

            return;
        }
        session_regenerate_id(true);
        $_SESSION['utilisateur'] = $compte['identifiant'];
        api() ? repondre([]) : Flight::redirect('/');
    }

    public function quitter(): void
    {
        $_SESSION = [];
        session_destroy();
        api() ? repondre([]) : Flight::redirect('/connexion');
    }
}
