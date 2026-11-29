// Cliente -> Servidor: "intercale este pedaco ja ordenado com o vetor
// que voce ja tem" (resultado da ultima ordenacao/mergeamento).
// So um pedaco trafega pela rede; o outro ja esta no servidor.
public class PedidoDeMergeamento extends Comunicado
{
	private byte[] outro;

	public PedidoDeMergeamento (byte[] outro) throws Exception
	{
		if (outro==null)
			throw new Exception ("Pedaco ausente");

		this.outro = outro;
	}

	public byte[] getOutro ()
	{
		return this.outro;
	}

	public String toString ()
	{
		return "pedido de mergeamento com mais "+this.outro.length+" itens";
	}
}
