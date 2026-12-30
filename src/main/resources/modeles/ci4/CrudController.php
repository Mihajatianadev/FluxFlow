<?php

namespace App\Controllers;

use App\Libraries\Api;
use CodeIgniter\Database\Exceptions\DatabaseException;
use CodeIgniter\Exceptions\PageNotFoundException;

/**
 * Liste, ajout, modification et suppression, communs à toutes les tables.
 * Chaque contrôleur décrit seulement ses champs.
 */
abstract class CrudController extends BaseController
{
    protected string $modele;
    protected string $route;

    /** colonne => [type, obligatoire, unique, taille, modele] */
    protected array $champs = [];

    /** champ du formulaire => [modele, pivot, moi, autre] (relations plusieurs à plusieurs) */
    protected array $liens = [];

    public function index()
    {
        $choix = [];
        foreach ($this->champs as $nom => $champ) {
            if ($champ['type'] === 'choix') {
                $choix[$nom] = model($champ['modele'])->options();
            }
        }

        $donnees = [
            'route'  => $this->route,
            'champs' => $this->champs,
            'choix'  => $choix,
            'lignes' => model($this->modele)->orderBy('id', 'DESC')->paginate(20),
            'pager'  => model($this->modele)->pager,
        ];
        if (Api::demandee()) {
            $pages = $donnees['pager']->getPageCount();
            unset($donnees['pager']);

            return Api::repondre(['champs' => (object) $this->champs, 'choix' => (object) $choix, 'pages' => $pages] + $donnees);
        }

        return view('crud/liste', $donnees);
    }

    public function nouveau()
    {
        return $this->formulaire(null, [], []);
    }

    public function modifier(int $id)
    {
        $ligne = $this->trouver($id);
        foreach ($this->liens as $nom => $lien) {
            $lignes = db_connect()->table($lien['pivot'])->where($lien['moi'], $id)->get()->getResultArray();
            $ligne[$nom] = array_column($lignes, $lien['autre']);
        }

        return $this->formulaire($id, $ligne, []);
    }

    public function enregistrer(?int $id = null)
    {
        if ($id !== null) {
            $this->trouver($id);
        }

        $donnees = [];
        $regles  = [];
        foreach ($this->champs as $nom => $champ) {
            $valeur = $this->request->getPost($nom);
            $valeur = is_string($valeur) ? trim($valeur) : '';
            if ($champ['type'] === 'booleen') {
                // En texte : une colonne booléenne de PostgreSQL refuse un entier.
                $donnees[$nom] = $valeur === '1' ? '1' : '0';
                continue;
            }
            if ($champ['type'] === 'decimal') {
                $valeur = str_replace(',', '.', $valeur);
            }
            $donnees[$nom] = $valeur;
            $regles[$nom]  = $this->regle($nom, $champ, $id);
        }

        $saisie = $donnees;
        foreach (array_keys($this->liens) as $nom) {
            $ids           = (array) $this->request->getPost($nom);
            $saisie[$nom] = array_unique(array_filter($ids, static fn ($v) => is_string($v) && ctype_digit($v)));
        }

        if ($regles !== [] && ! $this->validateData($donnees, $regles)) {
            return $this->formulaire($id, $saisie, $this->validator->getErrors());
        }

        foreach ($this->champs as $nom => $champ) {
            if ($donnees[$nom] === '' && ! $champ['obligatoire']) {
                $donnees[$nom] = null;
            } elseif ($champ['type'] === 'dateheure') {
                $donnees[$nom] = str_replace('T', ' ', $donnees[$nom]);
            }
        }

        $db = db_connect();
        // Sans cela, CodeIgniter ne signale pas les erreurs dans une transaction.
        $db->transException(true)->transBegin();
        try {
            $modele = model($this->modele);
            if ($id === null) {
                $db->table($modele->getTable())->insert($donnees === [] ? ['id' => null] : $donnees);
                $cle = $db->insertID();
            } else {
                $cle = $id;
                if ($donnees !== []) {
                    $db->table($modele->getTable())->where('id', $id)->update($donnees);
                }
            }
            foreach ($this->liens as $nom => $lien) {
                $db->table($lien['pivot'])->where($lien['moi'], $cle)->delete();
                foreach ($saisie[$nom] as $autre) {
                    $db->table($lien['pivot'])->insert([$lien['moi'] => $cle, $lien['autre'] => $autre]);
                }
            }
            $db->transCommit();
        } catch (DatabaseException $e) {
            $db->transRollback();
            log_message('error', $e->getMessage());

            return $this->formulaire($id, $saisie, ['La base a refusé ces valeurs : ' . $e->getMessage()]);
        }

        return Api::demandee() ? Api::repondre(['message' => 'Enregistré.'])
            : redirect()->to(site_url($this->route))->with('message', 'Enregistré.');
    }

    public function supprimer(int $id)
    {
        $this->trouver($id);
        try {
            model($this->modele)->delete($id);
        } catch (DatabaseException $e) {
            log_message('error', $e->getMessage());

            $texte = 'Suppression impossible : cette ligne est encore utilisée ailleurs.';

            return Api::demandee() ? Api::repondre(['erreurs' => [$texte]], 409)
                : redirect()->to(site_url($this->route))->with('erreur', $texte);
        }

        return Api::demandee() ? Api::repondre(['message' => 'Supprimé.'])
            : redirect()->to(site_url($this->route))->with('message', 'Supprimé.');
    }

    private function regle(string $nom, array $champ, ?int $id): string
    {
        $regles = [$champ['obligatoire'] ? 'required' : 'permit_empty'];
        $regles[] = match ($champ['type']) {
            'entier'    => 'integer',
            'decimal'   => 'decimal',
            'choix'     => 'is_natural_no_zero',
            'date'      => 'valid_date[Y-m-d]',
            'dateheure' => 'valid_date[Y-m-d\TH:i]',
            'texte'     => 'max_length[' . $champ['taille'] . ']',
            default     => 'string',
        };
        if ($champ['unique']) {
            $table    = model($this->modele)->getTable();
            $regles[] = 'is_unique[' . $table . '.' . $nom . ($id === null ? '' : ',id,' . $id) . ']';
        }

        return implode('|', $regles);
    }

    private function trouver(int $id): array
    {
        return model($this->modele)->find($id) ?? throw PageNotFoundException::forPageNotFound();
    }

    private function formulaire(?int $id, array $valeurs, array $erreurs)
    {
        $choix = [];
        foreach ($this->champs as $nom => $champ) {
            if ($champ['type'] === 'choix') {
                $choix[$nom] = model($champ['modele'])->options();
            }
        }
        foreach ($this->liens as $nom => $lien) {
            $choix[$nom] = model($lien['modele'])->options();
        }

        $donnees = [
            'route'   => $this->route,
            'champs'  => $this->champs,
            'liens'   => $this->liens,
            'choix'   => $choix,
            'id'      => $id,
            'valeurs' => $valeurs,
            'erreurs' => $erreurs,
        ];
        if (Api::demandee()) {
            $donnees['erreurs'] = array_values($erreurs);
            foreach (['champs', 'liens', 'choix', 'valeurs'] as $cle) {
                $donnees[$cle] = (object) $donnees[$cle];
            }

            return Api::repondre($donnees);
        }

        return view('crud/formulaire', $donnees);
    }
}
