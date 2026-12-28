describe(__filename, function () {
  it('opens a permalink with the current facet when a click does not focus the link', function () {
    cy.loadAndVisitProject('food.small');
    cy.columnActionClick('Water', ['Facet', 'Text facet']);

    // A native click does not focus the link, matching Safari pointer activation.
    cy.get('#project-permalink-button').then(($link) => {
      $link[0].click();
    });

    cy.location('search').should((search) => {
      const savedState = new URLSearchParams(search).get('ui');
      expect(savedState, 'saved UI state in the permalink').to.be.a('string');
      const uiState = JSON.parse(savedState);
      expect(uiState.facets).to.have.length(1);
      expect(uiState.facets[0].c.columnName).to.equal('Water');
    });
    cy.getFacetContainer('Water').should('exist');
  });
});
