<?php

namespace App\Models;

use App\Db;

abstract class CrudModel
{
    public string $table;

    /** Colonne affichée pour désigner une ligne ('' : son numéro). */
    public string $libelle = '';

    public function page(int $page, int $taille): array
    {
        $debut = max(0, $page - 1) * $taille;

        return Db::executer('SELECT * FROM ' . Db::nom($this->table) . " ORDER BY id DESC LIMIT $taille OFFSET $debut")->fetchAll();
    }

    public function compter(): int
    {
        return (int) Db::executer('SELECT COUNT(*) FROM ' . Db::nom($this->table))->fetchColumn();
    }

    public function trouver(int $id): ?array
    {
        return Db::executer('SELECT * FROM ' . Db::nom($this->table) . ' WHERE id = ?', [$id])->fetch() ?: null;
    }

    public function existeDeja(string $colonne, $valeur, ?int $sauf): bool
    {
        $sql = 'SELECT COUNT(*) FROM ' . Db::nom($this->table) . ' WHERE ' . Db::nom($colonne) . ' = ? AND id <> ?';

        return Db::executer($sql, [$valeur, $sauf ?? 0])->fetchColumn() > 0;
    }

    public function inserer(array $donnees): int
    {
        $colonnes = implode(', ', array_map([Db::class, 'nom'], array_keys($donnees)));
        $trous    = implode(', ', array_fill(0, count($donnees), '?'));
        Db::executer('INSERT INTO ' . Db::nom($this->table) . " ($colonnes) VALUES ($trous)", array_values($donnees));

        return (int) Db::pdo()->lastInsertId();
    }

    public function modifier(int $id, array $donnees): void
    {
        $affectations = implode(', ', array_map(static fn ($c) => Db::nom($c) . ' = ?', array_keys($donnees)));
        Db::executer('UPDATE ' . Db::nom($this->table) . " SET $affectations WHERE id = ?", [...array_values($donnees), $id]);
    }

    public function supprimer(int $id): void
    {
        Db::executer('DELETE FROM ' . Db::nom($this->table) . ' WHERE id = ?', [$id]);
    }

    /** @return array<int, string> id => texte, pour les listes de choix. */
    public function options(): array
    {
        $tri     = $this->libelle !== '' ? Db::nom($this->libelle) : 'id';
        $options = [];
        foreach (Db::executer('SELECT * FROM ' . Db::nom($this->table) . " ORDER BY $tri") as $ligne) {
            $options[$ligne['id']] = $this->libelle !== '' ? (string) $ligne[$this->libelle] : '#' . $ligne['id'];
        }

        return $options;
    }
}
