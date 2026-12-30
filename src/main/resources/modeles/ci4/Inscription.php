<?php

namespace App\Controllers;

use App\Libraries\Api;

class Inscription extends BaseController
{
    public function index()
    {
        return $this->page(['erreurs' => [], 'identifiant' => '']);
    }

    public function valider()
    {
        $donnees = [
            'identifiant'  => trim((string) $this->request->getPost('identifiant')),
            'mot_de_passe' => (string) $this->request->getPost('mot_de_passe'),
            'confirmation' => (string) $this->request->getPost('confirmation'),
        ];
        if (! service('throttler')->check('i' . md5($this->request->getIPAddress()), 5, MINUTE)) {
            return $this->page(['erreurs' => ['Trop d\'essais. Patientez une minute.'], 'identifiant' => '']);
        }
        $regles = [
            'identifiant'  => 'required|regex_match[/^[A-Za-z0-9_.-]{3,50}$/]|is_unique[devflow_utilisateur.identifiant]',
            'mot_de_passe' => 'required|min_length[6]|max_length[72]',
            'confirmation' => 'required|matches[mot_de_passe]',
        ];
        if (! $this->validateData($donnees, $regles)) {
            return $this->page(['erreurs' => $this->validator->getErrors(), 'identifiant' => $donnees['identifiant']]);
        }

        db_connect()->table('devflow_utilisateur')->insert([
            'identifiant'  => $donnees['identifiant'],
            'mot_de_passe' => password_hash($donnees['mot_de_passe'], PASSWORD_DEFAULT),
        ]);
        session()->regenerate(true);
        session()->set('utilisateur', $donnees['identifiant']);

        return Api::demandee() ? Api::repondre([]) : redirect()->to(site_url('/'));
    }

    private function page(array $donnees)
    {
        return Api::demandee()
            ? Api::repondre(['erreurs' => array_values($donnees['erreurs'])])
            : view('inscription', $donnees);
    }
}
