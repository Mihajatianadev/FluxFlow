<?php

namespace App\Controllers;

use App\Libraries\Api;

class Connexion extends BaseController
{
    public function index()
    {
        return $this->page(['erreur' => null]);
    }

    public function valider()
    {
        // Cinq essais par minute et par adresse, contre les essais en série.
        if (! service('throttler')->check(md5($this->request->getIPAddress()), 5, MINUTE)) {
            return $this->page(['erreur' => 'Trop d\'essais. Patientez une minute.']);
        }

        $identifiant = (string) $this->request->getPost('identifiant');
        $motDePasse  = (string) $this->request->getPost('mot_de_passe');
        $compte      = db_connect()->table('devflow_utilisateur')->where('identifiant', $identifiant)->get()->getRowArray();

        if ($compte === null || ! password_verify($motDePasse, $compte['mot_de_passe'])) {
            return $this->page(['erreur' => 'Identifiant ou mot de passe incorrect.']);
        }

        session()->regenerate(true);
        session()->set('utilisateur', $compte['identifiant']);

        return Api::demandee() ? Api::repondre([]) : redirect()->to(site_url('/'));
    }

    public function quitter()
    {
        session()->destroy();

        return Api::demandee() ? Api::repondre([]) : redirect()->to(site_url('connexion'));
    }

    private function page(array $donnees)
    {
        if (Api::demandee()) {
            $erreurs = $donnees['erreur'] ?? null;

            return Api::repondre(['erreurs' => $erreurs === null ? [] : [$erreurs], 'inscription' => config('Acces')->inscription]);
        }

        return view('connexion', $donnees);
    }
}
