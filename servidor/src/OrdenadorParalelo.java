// Ordena um vetor usando todos os processadores da maquina:
// divide em pedacos, uma Ordenadora (thread) por pedaco, e
// intercala aos pares com Misturadoras ate sobrar um unico vetor.
// (logica da opcao 2 do Main da atividade 1)
public class OrdenadorParalelo
{
	public static byte[] ordenar (byte[] vetor) throws Exception
	{
		if (vetor==null)
			throw new Exception ("Vetor ausente");

		// Com apenas um processador, usa uma tarefa.
		int qtd = Math.max (1, Runtime.getRuntime().availableProcessors() - 1);

		byte[][] pedacos = new byte[qtd][];
		int tamanhoBase  = vetor.length / qtd;
		int resto        = vetor.length % qtd;
		int posicao      = 0;

		for (int i=0; i<qtd; i++)
		{
			int tamanho = tamanhoBase + (i<resto ? 1 : 0);
			pedacos[i]  = new byte[tamanho];
			System.arraycopy (vetor, posicao, pedacos[i], 0, tamanho);
			posicao += tamanho;
		}

		Ordenadora[] ordenadoras = new Ordenadora[qtd];
		for (int i=0; i<qtd; i++)
		{
			ordenadoras[i] = new Ordenadora (pedacos[i]);
			ordenadoras[i].start();
		}
		for (int i=0; i<qtd; i++)
			ordenadoras[i].join();

		byte[][] ordenados = new byte[qtd][];
		for (int i=0; i<qtd; i++)
			ordenados[i] = ordenadoras[i].getResultado();

		while (ordenados.length>1)
		{
			int pares = ordenados.length / 2;
			int sobra = ordenados.length % 2;

			Misturadora[] misturadoras = new Misturadora[pares];
			for (int i=0; i<pares; i++)
			{
				misturadoras[i] = new Misturadora (ordenados[2*i], ordenados[2*i+1]);
				misturadoras[i].start();
			}
			for (int i=0; i<pares; i++)
				misturadoras[i].join();

			byte[][] proxima = new byte[pares+sobra][];
			for (int i=0; i<pares; i++)
				proxima[i] = misturadoras[i].getResultado();
			if (sobra==1)
				proxima[pares] = ordenados[ordenados.length-1]; // sem par, segue intacto

			ordenados = proxima;
		}

		return ordenados[0];
	}
}
